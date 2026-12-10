package com.birdnest.market.product;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/** Flow test of flow 1: a user logs in and lists the products. */
class ProductFlowTest extends PostgresTestBase {

  private static final String PASSWORD = "Password#123";
  private static final String PRODUCTS_PATH = "/api/products";
  private static final int PRODUCT_COUNT = 2;
  private static final long CLEANED_MIN_PRICE = 2600000L;
  private static final long RAW_MIN_PRICE = 1700000L;

  private final MockMvc mockMvc;
  private final ApiTestSupport support;

  @Autowired
  ProductFlowTest(MockMvc mockMvc, ApiTestSupport support) {
    this.mockMvc = mockMvc;
    this.support = support;
  }

  @Test
  void userLogsInAndListsProducts() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, PASSWORD);

    // 1. The user logs in: 200 with an access token.
    JsonNode tokens = support.login(phone, PASSWORD);
    String token = tokens.get("accessToken").asText();
    assertFalse(token.isEmpty());

    // 2. The user lists the products: 200, two products with the minimum prices.
    mockMvc.perform(get(PRODUCTS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(PRODUCT_COUNT)))
        .andExpect(jsonPath("$[0].code").value("CLEANED_NEST"))
        .andExpect(jsonPath("$[0].minPricePer100g").value(CLEANED_MIN_PRICE))
        .andExpect(jsonPath("$[1].code").value("RAW_NEST"))
        .andExpect(jsonPath("$[1].minPricePer100g").value(RAW_MIN_PRICE));
  }
}
