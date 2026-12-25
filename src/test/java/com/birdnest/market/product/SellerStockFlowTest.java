package com.birdnest.market.product;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.product.entity.ProductCode;
import com.birdnest.market.product.entity.SellerPrice;
import com.birdnest.market.product.entity.SellerPriceId;
import com.birdnest.market.product.entity.SellerStock;
import com.birdnest.market.product.entity.SellerStockId;
import com.birdnest.market.product.repository.SellerPriceRepository;
import com.birdnest.market.product.repository.SellerStockRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Flow test of flow 2: a seller sets stock and price, the admin reads the stock, the seller is
 * revoked, and the revoked seller keeps the rows but cannot change them.
 */
class SellerStockFlowTest extends PostgresTestBase {

  private static final String STOCK_PATH = "/api/seller/stock/{productCode}";
  private static final String PRICE_PATH = "/api/seller/prices/{productCode}";
  private static final String SELLER_STOCK_PATH = "/api/seller/stock";
  private static final String SELLER_PRICES_PATH = "/api/seller/prices";
  private static final String ADMIN_STOCK_PATH = "/api/admin/sellers/{userId}/stock";
  private static final String REVOKE_PATH = "/api/admin/users/{id}/seller/revoke";
  private static final String REVOKE_BODY = "{\"reason\":\"Test revoke\"}";
  private static final String RAW = "RAW_NEST";
  private static final long STOCK_GRAMS = 1050L;
  private static final long PRICE_PER_100G = 1800000L;
  private static final String STOCK_BODY = "{\"amount\":1.05,\"unit\":\"KG\"}";
  private static final String PRICE_BODY = "{\"pricePer100g\":1800000}";

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ProductTestSupport products;
  private final AppUserRepository users;
  private final SellerStockRepository stocks;
  private final SellerPriceRepository prices;

  @Autowired
  SellerStockFlowTest(MockMvc mockMvc, ApiTestSupport support, ProductTestSupport products,
      AppUserRepository users, SellerStockRepository stocks, SellerPriceRepository prices) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.products = products;
    this.users = users;
    this.stocks = stocks;
    this.prices = prices;
  }

  @Test
  void sellerSetsStockAndPriceThenIsRevoked() throws Exception {
    String token = products.newSellerToken();
    long sellerId = products.userId(token);
    assertTrue(userOf(sellerId).isSeller());

    // 1. The seller sets the stock: 200 "1 kg 50 g", and the row has 1050 g.
    mockMvc.perform(put(STOCK_PATH, RAW)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
            .contentType(MediaType.APPLICATION_JSON)
            .content(STOCK_BODY))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.quantity.text").value("1 kg 50 g"));
    assertEquals(STOCK_GRAMS, stockOf(sellerId).getGrams());

    // 2. The seller sets the price: 200, and the row has the price.
    mockMvc.perform(put(PRICE_PATH, RAW)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
            .contentType(MediaType.APPLICATION_JSON)
            .content(PRICE_BODY))
        .andExpect(status().isOk());
    assertEquals(PRICE_PER_100G, priceOf(sellerId).getPricePer100g());

    // 3. The seller reads own stock and prices: 200, one row each.
    mockMvc.perform(get(SELLER_STOCK_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)));
    mockMvc.perform(get(SELLER_PRICES_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)));

    // 4. The admin reads the stock of the seller: 200, one row.
    String admin = products.adminToken();
    mockMvc.perform(get(ADMIN_STOCK_PATH, sellerId)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(admin)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].productCode").value(RAW));

    // 5. The admin revokes the seller: 200, and the flag is false in the database.
    mockMvc.perform(post(REVOKE_PATH, sellerId)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(admin))
            .contentType(MediaType.APPLICATION_JSON)
            .content(REVOKE_BODY))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.seller").value(false));
    assertFalse(userOf(sellerId).isSeller());

    // 6. The revoked seller cannot change the stock: 403 AUTH-002, and the row is unchanged.
    mockMvc.perform(put(STOCK_PATH, RAW)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
            .contentType(MediaType.APPLICATION_JSON)
            .content(STOCK_BODY))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
    assertEquals(STOCK_GRAMS, stockOf(sellerId).getGrams());

    // 7. The revoked seller still reads the kept rows: 200, one row.
    mockMvc.perform(get(SELLER_STOCK_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)));
  }

  private AppUser userOf(long userId) {
    return users.findById(userId).orElseThrow(IllegalStateException::new);
  }

  private SellerStock stockOf(long sellerId) {
    return stocks.findById(new SellerStockId(sellerId, ProductCode.RAW_NEST))
        .orElseThrow(IllegalStateException::new);
  }

  private SellerPrice priceOf(long sellerId) {
    return prices.findById(new SellerPriceId(sellerId, ProductCode.RAW_NEST))
        .orElseThrow(IllegalStateException::new);
  }
}
