package com.birdnest.market.listing.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.CACHE_CONTROL;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.listing.config.CloudinaryProperties;
import com.birdnest.market.product.ProductTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** API tests of the photo upload ticket. */
class SellerPhotoApiTest extends PostgresTestBase {

  private static final String UPLOADS_PATH = "/api/seller/photo-uploads";
  private static final String LOCK_PATH = "/api/admin/users/{id}/lock";
  private static final String REVOKE_PATH = "/api/admin/users/{id}/seller/revoke";
  private static final String SECRET = "fake-secret-for-tests";
  private static final String CODE = "$.code";

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ProductTestSupport products;
  private final CloudinaryProperties cloudinary;

  @Autowired
  SellerPhotoApiTest(MockMvc mockMvc, ApiTestSupport support, ProductTestSupport products,
      CloudinaryProperties cloudinary) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.products = products;
    this.cloudinary = cloudinary;
  }

  @Test
  void sellerGetsTicket() throws Exception {
    String token = products.newSellerToken();
    long sellerId = products.userId(token);

    ticket(token)
        .andExpect(status().isOk())
        .andExpect(header().string(CACHE_CONTROL, containsString("no-store")))
        .andExpect(jsonPath("$.uploadUrl")
            .value("https://api.cloudinary.com/v1_1/demo-cloud/image/upload"))
        .andExpect(jsonPath("$.fields.allowed_formats").value("jpg,png,webp"))
        .andExpect(jsonPath("$.fields.overwrite").value("false"))
        .andExpect(jsonPath("$.fields.public_id",
            matchesPattern("listing-photos/" + sellerId + "/[0-9a-f-]{36}")))
        .andExpect(jsonPath("$.fields.timestamp", matchesPattern("[0-9]+")))
        .andExpect(jsonPath("$.fields.transformation")
            .value("c_limit,h_1600,w_1600/fl_force_strip"))
        .andExpect(jsonPath("$.fields.api_key").value("fake-key-for-tests"))
        .andExpect(jsonPath("$.fields.signature", matchesPattern("[0-9a-f]{64}")));
  }

  @Test
  void visitorIsRefused() throws Exception {
    mockMvc.perform(post(UPLOADS_PATH))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(CODE).value("AUTH-001"));
  }

  @Test
  void buyerIsRefused() throws Exception {
    ticket(products.newUserToken())
        .andExpect(status().isForbidden())
        .andExpect(jsonPath(CODE).value("AUTH-002"));
  }

  @Test
  void removedSellerWithOldTokenIsRefused() throws Exception {
    String token = products.newSellerToken();
    mockMvc.perform(post(REVOKE_PATH, products.userId(token))
            .header(AUTHORIZATION, support.bearer(products.adminToken()))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"reason\":\"Test revoke\"}"))
        .andExpect(status().isOk());

    ticket(token)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath(CODE).value("AUTH-002"));
  }

  @Test
  void lockedSellerIsRefused() throws Exception {
    String token = products.newSellerToken();
    mockMvc.perform(post(LOCK_PATH, products.userId(token))
            .header(AUTHORIZATION, support.bearer(products.adminToken())))
        .andExpect(status().isOk());

    ticket(token)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath(CODE).value("AUTH-004"));
  }

  @Test
  void ticketNeverShowsTheSecret() throws Exception {
    ticket(products.newSellerToken())
        .andExpect(status().isOk())
        .andExpect(content().string(not(containsString(SECRET))));
  }

  @Test
  void ticketIsNotAvailableWithoutSettings() throws Exception {
    String token = products.newSellerToken();
    cloudinary.setApiSecret("");
    try {
      ticket(token)
          .andExpect(status().isServiceUnavailable())
          .andExpect(jsonPath(CODE).value("LST-007"));
    } finally {
      cloudinary.setApiSecret(SECRET);
    }
  }

  private ResultActions ticket(String token) throws Exception {
    return mockMvc.perform(post(UPLOADS_PATH).header(AUTHORIZATION, support.bearer(token)));
  }
}
