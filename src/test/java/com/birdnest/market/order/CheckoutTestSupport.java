package com.birdnest.market.order;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.birdnest.market.common.ApiTestSupport;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Helper of the checkout API tests. It posts a checkout, with or without a token. */
@Component
public class CheckoutTestSupport {

  private static final String CHECKOUT_PATH = "/api/cart/checkout";

  private final MockMvc mockMvc;
  private final ApiTestSupport support;

  /**
   * Creates the helper.
   *
   * @param mockMvc the MockMvc of the test context
   * @param support the API test helper
   */
  public CheckoutTestSupport(MockMvc mockMvc, ApiTestSupport support) {
    this.mockMvc = mockMvc;
    this.support = support;
  }

  /**
   * Checks out the cart of the caller.
   *
   * @param token the access token, or null to send no token
   * @param body the request body, for example {@code {}}
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions checkout(String token, String body) throws Exception {
    MockHttpServletRequestBuilder request = post(CHECKOUT_PATH)
        .contentType(MediaType.APPLICATION_JSON)
        .content(body);
    if (token != null) {
      request.header(HttpHeaders.AUTHORIZATION, support.bearer(token));
    }
    return mockMvc.perform(request);
  }
}
