package com.birdnest.market.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.Role;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.auth.config.JwtProperties;
import com.birdnest.market.auth.repository.RefreshTokenRepository;
import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Flow test of flow 1: register, login, call the API, refresh, logout, and refresh again. */
class AccountFlowTest extends PostgresTestBase {

  private static final String PASSWORD = "Password#123";
  private static final String FULL_NAME = "Flow User";
  private static final String ADDRESS = "2 Flow Street";
  private static final String TOKEN_TYPE = "Bearer";
  private static final String REGISTER_PATH = "/api/accounts/register";
  private static final String REFRESH_PATH = "/api/auth/refresh";
  private static final String LOGOUT_PATH = "/api/auth/logout";
  private static final String ME_PATH = "/api/accounts/me";

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final MutableClock clock;
  private final ObjectMapper objectMapper;
  private final JwtProperties jwtProperties;
  private final AppUserRepository users;
  private final RefreshTokenRepository refreshTokens;

  @Autowired
  AccountFlowTest(MockMvc mockMvc, ApiTestSupport support, MutableClock clock,
      ObjectMapper objectMapper, JwtProperties jwtProperties, AppUserRepository users,
      RefreshTokenRepository refreshTokens) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.clock = clock;
    this.objectMapper = objectMapper;
    this.jwtProperties = jwtProperties;
    this.users = users;
    this.refreshTokens = refreshTokens;
  }

  @BeforeEach
  void resetClock() {
    clock.reset();
  }

  @Test
  void registerLoginCallRefreshLogoutFlow() throws Exception {
    String phone = support.nextPhone();

    // 1. Register: 201 with a USER profile, and one USER row in the database.
    MvcResult registered = mockMvc.perform(post(REGISTER_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content(registerBody(phone).toString()))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.role").value("USER"))
        .andExpect(jsonPath("$.phone").value(support.plus84(phone)))
        .andReturn();
    long userId = support.readJson(registered).get("id").asLong();
    assertEquals(Role.USER, userOf(userId).getRole());

    // 2. Login: 200 with both tokens, and one active refresh token row.
    JsonNode tokens = support.login(phone, PASSWORD);
    assertEquals(TOKEN_TYPE, tokens.get("tokenType").asText());
    assertEquals(jwtProperties.getAccessTtl().getSeconds(),
        tokens.get("accessExpiresIn").asLong());
    assertEquals(jwtProperties.getRefreshTtl().getSeconds(),
        tokens.get("refreshExpiresIn").asLong());
    assertEquals(1, refreshTokens.findByUserIdAndRevokedAtIsNull(userId).size());

    // 3. Call the API with the access token: 200 with the same user.
    String accessToken = tokens.get("accessToken").asText();
    mockMvc.perform(get(ME_PATH).header(HttpHeaders.AUTHORIZATION, support.bearer(accessToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(userId))
        .andExpect(jsonPath("$.role").value("USER"));

    // 4. Refresh: 200 with a new access token, and the new token works on the API.
    String refreshToken = tokens.get("refreshToken").asText();
    MvcResult refreshed = mockMvc.perform(post(REFRESH_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshBody(refreshToken).toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tokenType").value(TOKEN_TYPE))
        .andReturn();
    JsonNode refresh = support.readJson(refreshed);
    String newAccessToken = refresh.get("accessToken").asText();
    assertEquals(jwtProperties.getAccessTtl().getSeconds(),
        refresh.get("accessExpiresIn").asLong());
    mockMvc.perform(get(ME_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(newAccessToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(userId));

    // 5. Logout with the access token and the refresh token: 204, and the row is revoked.
    mockMvc.perform(post(LOGOUT_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(newAccessToken))
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshBody(refreshToken).toString()))
        .andExpect(status().isNoContent());
    assertTrue(refreshTokens.findByUserIdAndRevokedAtIsNull(userId).isEmpty());

    // 6. Refresh with the same token again: 401 AUTH-005.
    mockMvc.perform(post(REFRESH_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content(refreshBody(refreshToken).toString()))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-005"));
    assertTrue(refreshTokens.findByUserIdAndRevokedAtIsNull(userId).isEmpty());
  }

  private AppUser userOf(long userId) {
    return users.findById(userId).orElseThrow(IllegalStateException::new);
  }

  private ObjectNode registerBody(String phone) {
    return objectMapper.createObjectNode()
        .put("phone", phone)
        .put("password", PASSWORD)
        .put("fullName", FULL_NAME)
        .put("defaultAddress", ADDRESS);
  }

  private ObjectNode refreshBody(String refreshToken) {
    return objectMapper.createObjectNode().put("refreshToken", refreshToken);
  }
}
