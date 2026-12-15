package com.birdnest.market.product.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.product.ProductTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** API tests of seller stock (endpoints 2, 3, and 9) and the admin read of it (endpoint 11). */
class SellerStockApiTest extends PostgresTestBase {

  private static final String SELLER_STOCK_PATH = "/api/seller/stock";
  private static final String STOCK_PATH = SELLER_STOCK_PATH + "/{productCode}";
  private static final String ADMIN_STOCK_PATH = "/api/admin/sellers/{userId}/stock";
  private static final String RAW = "RAW_NEST";
  private static final String CLEANED = "CLEANED_NEST";
  private static final String UNKNOWN_PRODUCT = "UNKNOWN_NEST";
  private static final String KG = "KG";
  private static final String G = "G";
  private static final String TON = "TON";
  private static final long UNKNOWN_ID = Long.MAX_VALUE;
  private static final int GRAMS_1050 = 1050;
  private static final int GRAMS_50 = 50;
  private static final int GRAMS_1000 = 1000;
  private static final int GRAMS_MAX = 1000000;
  private static final long CLEANED_PRICE = 2600000L;

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ProductTestSupport products;
  private final ListingTestSupport listings;

  @Autowired
  SellerStockApiTest(MockMvc mockMvc, ApiTestSupport support, ProductTestSupport products,
      ListingTestSupport listings) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.products = products;
    this.listings = listings;
  }

  @Test
  void stockBelowPostsIsRejected() throws Exception {
    String token = listings.sellerWithLocation();
    putStock(token, CLEANED, stockBody("1", KG)).andExpect(status().isOk());
    listings.create(token, ListingTestSupport.postBody("Stock post",
            ListingTestSupport.line(CLEANED, CLEANED_PRICE, "1000", G)))
        .andExpect(status().isCreated());

    putStock(token, CLEANED, stockBody("500", G))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("LST-003"));
    putStock(token, CLEANED, stockBody("1", KG)).andExpect(status().isOk());
  }

  @Test
  void sellerSetsStockInKg() throws Exception {
    String token = products.newSellerToken();

    putStock(token, RAW, stockBody("1.05", KG))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.productCode").value(RAW))
        .andExpect(jsonPath("$.quantity.grams").value(GRAMS_1050))
        .andExpect(jsonPath("$.quantity.kg").value(1))
        .andExpect(jsonPath("$.quantity.g").value(GRAMS_50))
        .andExpect(jsonPath("$.quantity.text").value("1 kg 50 g"))
        .andExpect(jsonPath("$.updatedAt").isNotEmpty());
  }

  @Test
  void sellerSetsStockInGramsAndReplacesOld() throws Exception {
    String token = products.newSellerToken();
    putStock(token, RAW, stockBody("500", G)).andExpect(status().isOk());

    putStock(token, RAW, stockBody("1", KG))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.quantity.grams").value(GRAMS_1000));

    listOwn(token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].quantity.grams").value(GRAMS_1000));
  }

  @Test
  void stockAcceptsZeroAndMaximum() throws Exception {
    String token = products.newSellerToken();

    putStock(token, RAW, stockBody("0", G))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.quantity.text").value("0 g"));

    putStock(token, CLEANED, stockBody("1000", KG))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.quantity.grams").value(GRAMS_MAX))
        .andExpect(jsonPath("$.quantity.text").value("1000 kg"));
  }

  @Test
  void stockNotMultipleOfFiftyIsRejected() throws Exception {
    String token = products.newSellerToken();

    putStock(token, RAW, stockBody("30", G))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PRD-003"));
    putStock(token, RAW, stockBody("1.01", KG))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PRD-003"));
  }

  @Test
  void stockAboveMaximumOrNegativeIsRejected() throws Exception {
    String token = products.newSellerToken();

    putStock(token, RAW, stockBody("1000050", G))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PRD-003"));
    putStock(token, RAW, stockBody("-50", G))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PRD-003"));
  }

  @Test
  void stockTooManyDigitsIsRejected() throws Exception {
    String token = products.newSellerToken();

    putStock(token, RAW, stockBody("10000000", G))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
    putStock(token, RAW, stockBody("1.0001", KG))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void stockMissingFieldIsRejected() throws Exception {
    String token = products.newSellerToken();

    putStock(token, RAW, "{\"unit\":\"G\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void stockUnknownUnitIsRejected() throws Exception {
    String token = products.newSellerToken();

    putStock(token, RAW, stockBody("1", TON))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-002"));
  }

  @Test
  void stockUnknownProductIsNotFound() throws Exception {
    String token = products.newSellerToken();

    putStock(token, UNKNOWN_PRODUCT, stockBody("1", KG))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("PRD-001"));
  }

  @Test
  void nonSellerStockIsForbidden() throws Exception {
    String token = products.newUserToken();

    putStock(token, RAW, stockBody("1", KG))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
  }

  @Test
  void stockWithoutTokenIsUnauthorized() throws Exception {
    mockMvc.perform(put(STOCK_PATH, RAW)
            .contentType(MediaType.APPLICATION_JSON)
            .content(stockBody("1", KG)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
  }

  @Test
  void listOwnStockShowsOnlyOwnRows() throws Exception {
    String sellerA = products.newSellerToken();
    String sellerB = products.newSellerToken();
    putStock(sellerA, RAW, stockBody("1", KG)).andExpect(status().isOk());
    putStock(sellerB, CLEANED, stockBody("2", KG)).andExpect(status().isOk());

    listOwn(sellerA)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].productCode").value(RAW));
  }

  @Test
  void adminReadsStockOfSeller() throws Exception {
    String token = products.newSellerToken();
    long userId = products.userId(token);
    putStock(token, RAW, stockBody("1", KG)).andExpect(status().isOk());

    mockMvc.perform(get(ADMIN_STOCK_PATH, userId)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(products.adminToken())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].productCode").value(RAW))
        .andExpect(jsonPath("$[0].quantity.grams").value(GRAMS_1000));
  }

  @Test
  void adminStockOfUnknownUserIsNotFound() throws Exception {
    mockMvc.perform(get(ADMIN_STOCK_PATH, UNKNOWN_ID)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(products.adminToken())))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("ACC-003"));
  }

  @Test
  void userCannotUseAdminStock() throws Exception {
    String token = products.newUserToken();
    long userId = products.userId(token);

    mockMvc.perform(get(ADMIN_STOCK_PATH, userId)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
  }

  @Test
  void listOwnStockWithoutTokenIsUnauthorized() throws Exception {
    mockMvc.perform(get(SELLER_STOCK_PATH))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
  }

  @Test
  void adminStockWithoutTokenIsUnauthorized() throws Exception {
    mockMvc.perform(get(ADMIN_STOCK_PATH, UNKNOWN_ID))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
  }

  @Test
  void adminStockOfNonNumericUserIsRejected() throws Exception {
    mockMvc.perform(get(ADMIN_STOCK_PATH, "abc")
            .header(HttpHeaders.AUTHORIZATION, support.bearer(products.adminToken())))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void productCodeLongerThanMaximumIsRejected() throws Exception {
    String token = products.newSellerToken();

    putStock(token, longText(), stockBody("1", KG))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  private ResultActions putStock(String token, String productCode, String body)
      throws Exception {
    return mockMvc.perform(put(STOCK_PATH, productCode)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
        .contentType(MediaType.APPLICATION_JSON)
        .content(body));
  }

  private ResultActions listOwn(String token) throws Exception {
    return mockMvc.perform(get(SELLER_STOCK_PATH)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token)));
  }

  private static String longText() {
    return String.format("%" + (ValidationLimits.KEY_MAX + 1) + "s", "").replace(' ', 'A');
  }

  private static String stockBody(String amount, String unit) {
    return "{\"amount\":" + amount + ",\"unit\":\"" + unit + "\"}";
  }
}
