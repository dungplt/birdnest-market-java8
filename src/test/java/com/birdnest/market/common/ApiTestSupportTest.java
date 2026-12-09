package com.birdnest.market.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/** Proves the API test helpers and the test clock. */
class ApiTestSupportTest extends PostgresTestBase {

  private static final String ME_PATH = "/api/accounts/me";
  private static final String TEST_PASSWORD = "Password#123";
  private static final Instant FIXED_TIME = Instant.parse("2030-01-01T00:00:00Z");
  private static final Duration ADVANCE_BY = Duration.ofHours(1);

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final MutableClock clock;

  @Autowired
  ApiTestSupportTest(MockMvc mockMvc, ApiTestSupport support, MutableClock clock) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.clock = clock;
  }

  @BeforeEach
  void resetClock() {
    clock.reset();
  }

  @Test
  void registerLoginAndMeReturnsPlus84Phone() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String accessToken = support.login(phone, TEST_PASSWORD).get("accessToken").asText();

    mockMvc.perform(get(ME_PATH).header(HttpHeaders.AUTHORIZATION, support.bearer(accessToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.phone").value(support.plus84(phone)));
  }

  @Test
  void advanceMovesNow() {
    clock.setInstant(FIXED_TIME);
    clock.advance(ADVANCE_BY);

    assertEquals(FIXED_TIME.plus(ADVANCE_BY), clock.instant());
  }
}
