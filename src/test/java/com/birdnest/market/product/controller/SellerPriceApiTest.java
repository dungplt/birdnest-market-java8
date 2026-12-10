package com.birdnest.market.product.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.product.ProductTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** API tests of seller prices (endpoints 4, 5, and 9 of the API section). */
class SellerPriceApiTest extends PostgresTestBase {

  private static final String SELLER_PRICES_PATH = "/api/seller/prices";
  private static final String PRICE_PATH = SELLER_PRICES_PATH + "/{productCode}";
  private static final String RAW = "RAW_NEST";
  private static final String CLEANED = "CLEANED_NEST";
  private static final String UNKNOWN_PRODUCT = "UNKNOWN_NEST";
  private static final long RAW_MINIMUM = 1700000L;
  private static final long REPLACED_PRICE = 2000000L;

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ProductTestSupport products;

  @Autowired
  SellerPriceApiTest(MockMvc mockMvc, ApiTestSupport support, ProductTestSupport products) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.products = products;
  }

  @Test
  void sellerSetsPriceAtMinimum() throws Exception {
    String token = products.newSellerToken();

    putPrice(token, RAW, priceBody(String.valueOf(RAW_MINIMUM)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.productCode").value(RAW))
        .andExpect(jsonPath("$.pricePer100g").value(RAW_MINIMUM))
        .andExpect(jsonPath("$.updatedAt").isNotEmpty());
  }

  @Test
  void sellerReplacesPrice() throws Exception {
    String token = products.newSellerToken();
    putPrice(token, RAW, priceBody("1800000")).andExpect(status().isOk());

    putPrice(token, RAW, priceBody("2000000"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.pricePer100g").value(REPLACED_PRICE));

    listOwn(token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].pricePer100g").value(REPLACED_PRICE));
  }

  @Test
  void priceBelowMinimumIsRejected() throws Exception {
    String token = products.newSellerToken();

    putPrice(token, RAW, priceBody("1699999"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PRD-002"));
  }

  @Test
  void priceFractionOrAboveMaximumIsRejected() throws Exception {
    String token = products.newSellerToken();

    putPrice(token, RAW, priceBody("1800000.5"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
    putPrice(token, RAW, priceBody("100000001"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void priceMissingIsRejected() throws Exception {
    String token = products.newSellerToken();

    putPrice(token, RAW, "{}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void priceUnknownProductIsNotFound() throws Exception {
    String token = products.newSellerToken();

    putPrice(token, UNKNOWN_PRODUCT, priceBody("1800000"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("PRD-001"));
  }

  @Test
  void nonSellerPriceIsForbidden() throws Exception {
    String token = products.newUserToken();

    putPrice(token, RAW, priceBody("1800000"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
  }

  @Test
  void priceWithoutTokenIsUnauthorized() throws Exception {
    mockMvc.perform(put(PRICE_PATH, RAW)
            .contentType(MediaType.APPLICATION_JSON)
            .content(priceBody("1800000")))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
  }

  @Test
  void listOwnPricesShowsOnlyOwnRows() throws Exception {
    String sellerA = products.newSellerToken();
    String sellerB = products.newSellerToken();
    putPrice(sellerA, RAW, priceBody("1800000")).andExpect(status().isOk());
    putPrice(sellerB, CLEANED, priceBody("2700000")).andExpect(status().isOk());

    listOwn(sellerA)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].productCode").value(RAW));
  }

  @Test
  void listOwnPricesWithoutTokenIsUnauthorized() throws Exception {
    mockMvc.perform(get(SELLER_PRICES_PATH))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
  }

  @Test
  void productCodeLongerThanMaximumIsRejected() throws Exception {
    String token = products.newSellerToken();

    putPrice(token, longText(), priceBody("1800000"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void unreadablePriceBodyIsMalformed() throws Exception {
    String token = products.newSellerToken();

    putPrice(token, RAW, "{")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-002"));
  }

  private ResultActions putPrice(String token, String productCode, String body)
      throws Exception {
    return mockMvc.perform(put(PRICE_PATH, productCode)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
        .contentType(MediaType.APPLICATION_JSON)
        .content(body));
  }

  private ResultActions listOwn(String token) throws Exception {
    return mockMvc.perform(get(SELLER_PRICES_PATH)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token)));
  }

  private static String longText() {
    return String.format("%" + (ValidationLimits.KEY_MAX + 1) + "s", "").replace(' ', 'A');
  }

  private static String priceBody(String value) {
    return "{\"pricePer100g\":" + value + "}";
  }
}
