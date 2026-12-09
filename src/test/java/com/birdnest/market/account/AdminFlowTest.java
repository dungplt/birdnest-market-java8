package com.birdnest.market.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.Role;
import com.birdnest.market.account.repository.AppUserRepository;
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
import org.springframework.test.web.servlet.ResultActions;

/**
 * Flow test of flow 4: lock, a locked login and refresh, unlock, a role change, and a refresh
 * that shows the new role. It checks the row after each change.
 */
class AdminFlowTest extends PostgresTestBase {

  private static final String PASSWORD = "Password#123";
  private static final String FULL_NAME = "Locked User";
  private static final String ADDRESS = "4 Admin Street";
  private static final String ROLE_ADMIN = "ADMIN";
  private static final String REGISTER_PATH = "/api/accounts/register";
  private static final String LOGIN_PATH = "/api/auth/login";
  private static final String REFRESH_PATH = "/api/auth/refresh";
  private static final String ADMIN_USERS_PATH = "/api/admin/users";
  private static final String LOCK_PATH = ADMIN_USERS_PATH + "/{id}/lock";
  private static final String UNLOCK_PATH = ADMIN_USERS_PATH + "/{id}/unlock";
  private static final String ROLE_PATH = ADMIN_USERS_PATH + "/{id}/role";

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final MutableClock clock;
  private final ObjectMapper objectMapper;
  private final AppUserRepository users;
  private final RefreshTokenRepository refreshTokens;

  @Autowired
  AdminFlowTest(MockMvc mockMvc, ApiTestSupport support, MutableClock clock,
      ObjectMapper objectMapper, AppUserRepository users, RefreshTokenRepository refreshTokens) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.clock = clock;
    this.objectMapper = objectMapper;
    this.users = users;
    this.refreshTokens = refreshTokens;
  }

  @BeforeEach
  void resetClock() {
    clock.reset();
  }

  @Test
  void lockUnlockAndRoleChangeFlow() throws Exception {
    String phone = support.nextPhone();
    long userId = register(phone);
    final String oldRefreshToken = support.login(phone, PASSWORD).get("refreshToken").asText();
    String adminToken = support.loginAsSeedAdmin().get("accessToken").asText();

    // 1. The admin locks the user: 200 with locked true, and the database row is locked.
    mockMvc.perform(post(LOCK_PATH, userId)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(adminToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.locked").value(true));
    assertTrue(userOf(userId).isLocked());

    // 2. The locked user logs in with the right password: 403 AUTH-004.
    login(phone, PASSWORD)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-004"));

    // 3. The locked user refreshes with the old refresh token: 403 AUTH-004.
    refresh(oldRefreshToken)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-004"));
    assertFalse(refreshTokens.findByUserIdAndRevokedAtIsNull(userId).isEmpty());

    // 4. The admin unlocks the user: 200 with locked false, and the database row is unlocked.
    mockMvc.perform(post(UNLOCK_PATH, userId)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(adminToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.locked").value(false));
    assertFalse(userOf(userId).isLocked());

    // 5. The user logs in again: 200 with new tokens. The USER role is in the access token.
    JsonNode secondTokens = support.login(phone, PASSWORD);
    String userAccessToken = secondTokens.get("accessToken").asText();
    mockMvc.perform(get(ADMIN_USERS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(userAccessToken)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));

    // 6. The admin changes the role to ADMIN: 200 with role ADMIN, and the database row has it.
    ObjectNode roleBody = objectMapper.createObjectNode().put("role", ROLE_ADMIN);
    mockMvc.perform(put(ROLE_PATH, userId)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(adminToken))
            .contentType(MediaType.APPLICATION_JSON)
            .content(roleBody.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value(ROLE_ADMIN));
    assertEquals(Role.ADMIN, userOf(userId).getRole());

    // 7. The user refreshes: 200 with a new access token that has the ADMIN role.
    String userRefreshToken = secondTokens.get("refreshToken").asText();
    MvcResult refreshed = refresh(userRefreshToken)
        .andExpect(status().isOk())
        .andReturn();
    String newAccessToken = support.readJson(refreshed).get("accessToken").asText();
    mockMvc.perform(get(ADMIN_USERS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(newAccessToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items").isArray());
  }

  /** Registers a user with the USER role and returns its ID. */
  private long register(String phone) throws Exception {
    ObjectNode body = objectMapper.createObjectNode()
        .put("phone", phone)
        .put("password", PASSWORD)
        .put("fullName", FULL_NAME)
        .put("defaultAddress", ADDRESS);
    MvcResult result = mockMvc.perform(post(REGISTER_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body.toString()))
        .andExpect(status().isCreated())
        .andReturn();
    return support.readJson(result).get("id").asLong();
  }

  private ResultActions login(String phone, String password) throws Exception {
    ObjectNode body = objectMapper.createObjectNode()
        .put("phone", phone)
        .put("password", password);
    return mockMvc.perform(post(LOGIN_PATH)
        .contentType(MediaType.APPLICATION_JSON)
        .content(body.toString()));
  }

  private ResultActions refresh(String refreshToken) throws Exception {
    ObjectNode body = objectMapper.createObjectNode().put("refreshToken", refreshToken);
    return mockMvc.perform(post(REFRESH_PATH)
        .contentType(MediaType.APPLICATION_JSON)
        .content(body.toString()));
  }

  private AppUser userOf(long userId) {
    return users.findById(userId).orElseThrow(IllegalStateException::new);
  }
}
