package com.birdnest.market;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.PostgresTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

class HealthEndpointTest extends PostgresTestBase {

  private final MockMvc mockMvc;

  @Autowired
  HealthEndpointTest(MockMvc mockMvc) {
    this.mockMvc = mockMvc;
  }

  @Test
  void healthReturnsUpWithDatabaseUp() throws Exception {
    mockMvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.components.db.status").value("UP"));
  }

  @Test
  void envEndpointNeedsLogin() throws Exception {
    mockMvc.perform(get("/actuator/env"))
        .andExpect(status().isUnauthorized());
  }
}
