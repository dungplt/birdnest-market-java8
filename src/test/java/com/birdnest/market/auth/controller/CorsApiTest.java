package com.birdnest.market.auth.controller;

import static com.birdnest.market.listing.ListingTestSupport.line;
import static com.birdnest.market.listing.ListingTestSupport.postBody;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.product.ProductTestSupport;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/**
 * API tests of CORS and of the public GET paths. The dev profile (the default in tests) allows
 * http://localhost:3000, http://localhost:5173, and http://localhost:4502 (AEM author).
 */
class CorsApiTest extends PostgresTestBase {

  private static final String ALLOWED_ORIGIN = "http://localhost:3000";
  private static final String AEM_ORIGIN = "http://localhost:4502";
  private static final String OTHER_ORIGIN = "http://evil.example";
  private static final String HEALTH_PATH = "/actuator/health";
  private static final String ME_PATH = "/api/accounts/me";
  private static final String LISTINGS_PATH = "/api/listings";
  private static final String LISTING_DETAIL_PATH = "/api/listings/{id}";
  private static final String STORE_PATH = "/api/stores/{sellerId}";
  private static final String PROVINCES_PATH = "/api/locations/provinces";
  private static final String SELLER_LISTINGS_PATH = "/api/seller/listings";
  private static final String CART_PATH = "/api/cart";
  private static final String CART_ITEM_PATH = "/api/cart/items/1/RAW_NEST";
  private static final String TEST_PASSWORD = "Password#123";
  private static final String ACCESS_TOKEN_FIELD = "accessToken";
  private static final String FLIPPED_A = "A";
  private static final String FLIPPED_B = "B";
  private static final String RAW_NEST = "RAW_NEST";
  private static final long RAW_PRICE = 1800000L;
  private static final String ZERO_GRAMS = "0";
  private static final String UNIT_KG = "KG";
  private static final String TITLE = "Public post";
  private static final long UNKNOWN_ID = Long.MAX_VALUE;
  private static final String CODE_LST_001 = "LST-001";
  private static final String CODE_LST_005 = "LST-005";

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ProductTestSupport products;
  private final ListingTestSupport listings;

  @Autowired
  CorsApiTest(MockMvc mockMvc, ApiTestSupport support, ProductTestSupport products,
      ListingTestSupport listings) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.products = products;
    this.listings = listings;
  }

  @Test
  void allowedOriginGetsCorsHeaders() throws Exception {
    mockMvc.perform(options(ME_PATH)
            .header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN)
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization"))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED_ORIGIN))
        .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
            containsString("Authorization")));
    mockMvc.perform(get(HEALTH_PATH).header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED_ORIGIN));
  }

  @Test
  void otherOriginIsRefused() throws Exception {
    mockMvc.perform(options(ME_PATH)
            .header(HttpHeaders.ORIGIN, OTHER_ORIGIN)
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
        .andExpect(status().isForbidden())
        .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    mockMvc.perform(get(HEALTH_PATH).header(HttpHeaders.ORIGIN, OTHER_ORIGIN))
        .andExpect(status().isForbidden())
        .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
  }

  @Test
  void aemAuthorOriginIsAllowed() throws Exception {
    mockMvc.perform(get(LISTINGS_PATH).header(HttpHeaders.ORIGIN, AEM_ORIGIN))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, AEM_ORIGIN));
  }

  /**
   * The public GET paths answer without a token. The list, the provinces, an own post, and an own
   * store give 200. The unknown IDs give their error codes.
   */
  @Test
  void publicGetPathsDoNotNeedToken() throws Exception {
    String token = listings.sellerWithLocation();
    long postId = listings.idOf(listings.create(token,
        postBody(TITLE, line(RAW_NEST, RAW_PRICE, ZERO_GRAMS, UNIT_KG))));
    long sellerId = products.userId(token);

    mockMvc.perform(get(LISTINGS_PATH)).andExpect(status().isOk());
    mockMvc.perform(get(PROVINCES_PATH)).andExpect(status().isOk());
    mockMvc.perform(get(LISTING_DETAIL_PATH, postId)).andExpect(status().isOk());
    mockMvc.perform(get(STORE_PATH, sellerId)).andExpect(status().isOk());
    mockMvc.perform(get(LISTING_DETAIL_PATH, UNKNOWN_ID))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value(CODE_LST_001));
    mockMvc.perform(get(STORE_PATH, UNKNOWN_ID))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value(CODE_LST_005));
  }

  @Test
  void otherPathsStillNeedToken() throws Exception {
    mockMvc.perform(post(LISTINGS_PATH))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get(SELLER_LISTINGS_PATH))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/listings/1/x"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void tamperedTokenOnPublicPathIsUnauthorized() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String token = support.login(phone, TEST_PASSWORD).get(ACCESS_TOKEN_FIELD).asText();

    mockMvc.perform(get(LISTINGS_PATH).header(HttpHeaders.AUTHORIZATION,
            support.bearer(tamper(token))))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void allowedOriginCanDeleteCartItems() throws Exception {
    for (String path : Arrays.asList(CART_PATH, CART_ITEM_PATH)) {
      mockMvc.perform(options(path)
              .header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN)
              .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "DELETE")
              .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization"))
          .andExpect(status().isOk())
          .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS,
              containsString("DELETE")));
    }
  }

  /** Flips the first character of the signature, so the signature no longer matches. */
  private static String tamper(String token) {
    int signatureStart = token.lastIndexOf('.') + 1;
    String first = token.substring(signatureStart, signatureStart + 1);
    String replacement = FLIPPED_A.equals(first) ? FLIPPED_B : FLIPPED_A;
    return token.substring(0, signatureStart) + replacement
        + token.substring(signatureStart + 1);
  }
}
