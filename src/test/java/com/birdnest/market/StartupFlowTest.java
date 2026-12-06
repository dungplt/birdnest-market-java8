package com.birdnest.market;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.PostgresTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

class StartupFlowTest extends PostgresTestBase {

  private final MockMvc mockMvc;
  private final JdbcTemplate jdbcTemplate;

  @Autowired
  StartupFlowTest(MockMvc mockMvc, JdbcTemplate jdbcTemplate) {
    this.mockMvc = mockMvc;
    this.jdbcTemplate = jdbcTemplate;
  }

  @Test
  void startupAppliesBaselineAndReportsHealthy() throws Exception {
    // Step 1: the Spring context started. The test instance receives it.

    // Step 2: Flyway applied version 1 and reports success.
    String version = jdbcTemplate.queryForObject(
        "SELECT version FROM flyway_schema_history WHERE version = '1'", String.class);
    assertEquals("1", version);
    Boolean success = jdbcTemplate.queryForObject(
        "SELECT success FROM flyway_schema_history WHERE version = '1'", Boolean.class);
    assertTrue(success);

    // Step 3: each pooled connection uses UTC.
    String timeZone = jdbcTemplate.queryForObject("SHOW TIME ZONE", String.class);
    assertEquals("UTC", timeZone);

    // Step 4: the health endpoint reports UP.
    mockMvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"));
  }
}
