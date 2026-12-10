package com.birdnest.market.product.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.product.ProductTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/** API tests of the product list (endpoint 1). */
class ProductApiTest extends PostgresTestBase {

  private static final String PRODUCTS_PATH = "/api/products";
  private static final long CLEANED_MIN_PRICE = 2600000L;
  private static final long RAW_MIN_PRICE = 1700000L;

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ProductTestSupport products;

  @Autowired
  ProductApiTest(MockMvc mockMvc, ApiTestSupport support, ProductTestSupport products) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.products = products;
  }

  @Test
  void listProductsReturnsSeedWithMinimumPrices() throws Exception {
    String token = products.newUserToken();

    mockMvc.perform(get(PRODUCTS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].code").value("CLEANED_NEST"))
        .andExpect(jsonPath("$[0].minPricePer100g").value(CLEANED_MIN_PRICE))
        .andExpect(jsonPath("$[1].code").value("RAW_NEST"))
        .andExpect(jsonPath("$[1].minPricePer100g").value(RAW_MIN_PRICE));
  }

  @Test
  void listProductsWithoutTokenIsUnauthorized() throws Exception {
    mockMvc.perform(get(PRODUCTS_PATH))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
  }
}
