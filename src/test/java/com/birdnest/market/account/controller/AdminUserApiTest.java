package com.birdnest.market.account.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.ValidationLimits;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** API tests of endpoints 11 to 14: user list, lock, unlock, and role change. */
class AdminUserApiTest extends PostgresTestBase {

  private static final String USERS_PATH = "/api/admin/users";
  private static final String ME_PATH = "/api/accounts/me";
  private static final String LOCK_SUFFIX = "/lock";
  private static final String UNLOCK_SUFFIX = "/unlock";
  private static final String ROLE_SUFFIX = "/role";
  private static final String PAGE_PARAM = "page";
  private static final String SIZE_PARAM = "size";
  private static final String ROLE_FIELD = "role";
  private static final String ROLE_ADMIN = "ADMIN";
  private static final String ROLE_USER = "USER";
  private static final String UNKNOWN_ROLE = "ROOT";
  private static final String TEST_PASSWORD = "Password#123";
  private static final String ACCESS_TOKEN = "accessToken";
  private static final long UNKNOWN_ID = 999999999L;
  private static final int SMALL_PAGE_SIZE = 2;

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final MutableClock clock;
  private final ObjectMapper objectMapper;

  @Autowired
  AdminUserApiTest(MockMvc mockMvc, ApiTestSupport support, MutableClock clock,
      ObjectMapper objectMapper) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.clock = clock;
    this.objectMapper = objectMapper;
  }

  @BeforeEach
  void resetClock() {
    clock.reset();
  }

  @Test
  void listUsersPaged() throws Exception {
    String admin = adminToken();
    call(get(USERS_PATH).param(PAGE_PARAM, "0")
            .param(SIZE_PARAM, String.valueOf(SMALL_PAGE_SIZE)), admin)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(SMALL_PAGE_SIZE))
        .andExpect(jsonPath("$.items.length()").value(SMALL_PAGE_SIZE))
        .andExpect(jsonPath("$.totalElements").isNumber());
  }

  @Test
  void listUsersUsesDefaultSize() throws Exception {
    call(get(USERS_PATH), adminToken())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.size").value(ValidationLimits.PAGE_SIZE_DEFAULT));
  }

  @Test
  void listUsersRejectsSizeOver100() throws Exception {
    String tooBig = String.valueOf(ValidationLimits.PAGE_SIZE_MAX + 1);
    call(get(USERS_PATH).param(SIZE_PARAM, tooBig), adminToken())
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void listUsersForbiddenForUser() throws Exception {
    call(get(USERS_PATH), userToken())
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
  }

  @Test
  void listUsersUnauthorized() throws Exception {
    call(get(USERS_PATH), null)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
  }

  @Test
  void lockUserSetsFlag() throws Exception {
    long userId = newUserId();
    call(post(pathOf(userId, LOCK_SUFFIX)), adminToken())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(userId))
        .andExpect(jsonPath("$.locked").value(true));
  }

  @Test
  void lockUserTwiceReturnsOk() throws Exception {
    long userId = newUserId();
    String admin = adminToken();
    call(post(pathOf(userId, LOCK_SUFFIX)), admin)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.locked").value(true));
    call(post(pathOf(userId, LOCK_SUFFIX)), admin)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.locked").value(true));
  }

  @Test
  void lockUnknownUserReturns404() throws Exception {
    call(post(pathOf(UNKNOWN_ID, LOCK_SUFFIX)), adminToken())
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("ACC-003"));
  }

  @Test
  void lockSelfReturns409() throws Exception {
    String admin = adminToken();
    call(post(pathOf(idOf(admin), LOCK_SUFFIX)), admin)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ACC-004"));
  }

  @Test
  void lockForbiddenForUser() throws Exception {
    call(post(pathOf(newUserId(), LOCK_SUFFIX)), userToken())
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
  }

  @Test
  void unlockUserClearsFlag() throws Exception {
    long userId = newUserId();
    String admin = adminToken();
    call(post(pathOf(userId, LOCK_SUFFIX)), admin).andExpect(status().isOk());
    call(post(pathOf(userId, UNLOCK_SUFFIX)), admin)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.locked").value(false));
  }

  @Test
  void unlockUnknownUserReturns404() throws Exception {
    call(post(pathOf(UNKNOWN_ID, UNLOCK_SUFFIX)), adminToken())
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("ACC-003"));
  }

  @Test
  void unlockForbiddenForUser() throws Exception {
    call(post(pathOf(newUserId(), UNLOCK_SUFFIX)), userToken())
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
  }

  @Test
  void changeRoleToAdmin() throws Exception {
    long userId = newUserId();
    call(put(pathOf(userId, ROLE_SUFFIX)).contentType(MediaType.APPLICATION_JSON)
            .content(roleBody(ROLE_ADMIN).toString()), adminToken())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(userId))
        .andExpect(jsonPath("$.role").value(ROLE_ADMIN));
  }

  @Test
  void changeRoleRejectsUnknownRole() throws Exception {
    call(put(pathOf(newUserId(), ROLE_SUFFIX)).contentType(MediaType.APPLICATION_JSON)
            .content(roleBody(UNKNOWN_ROLE).toString()), adminToken())
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void changeRoleSelfReturns409() throws Exception {
    String admin = adminToken();
    call(put(pathOf(idOf(admin), ROLE_SUFFIX)).contentType(MediaType.APPLICATION_JSON)
            .content(roleBody(ROLE_USER).toString()), admin)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ACC-004"));
  }

  @Test
  void changeRoleUnknownUserReturns404() throws Exception {
    call(put(pathOf(UNKNOWN_ID, ROLE_SUFFIX)).contentType(MediaType.APPLICATION_JSON)
            .content(roleBody(ROLE_ADMIN).toString()), adminToken())
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("ACC-003"));
  }

  @Test
  void changeRoleForbiddenForUser() throws Exception {
    call(put(pathOf(newUserId(), ROLE_SUFFIX)).contentType(MediaType.APPLICATION_JSON)
            .content(roleBody(ROLE_ADMIN).toString()), userToken())
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
  }

  private String adminToken() throws Exception {
    return support.createAdmin().get(ACCESS_TOKEN).asText();
  }

  private String userToken() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    return support.login(phone, TEST_PASSWORD).get(ACCESS_TOKEN).asText();
  }

  private long newUserId() throws Exception {
    String phone = support.nextPhone();
    return support.register(phone, TEST_PASSWORD).get("id").asLong();
  }

  private long idOf(String token) throws Exception {
    MvcResult result = call(get(ME_PATH), token).andReturn();
    JsonNode profile = support.readJson(result);
    return profile.get("id").asLong();
  }

  private static String pathOf(long userId, String suffix) {
    return USERS_PATH + "/" + userId + suffix;
  }

  private ObjectNode roleBody(String role) {
    return objectMapper.createObjectNode().put(ROLE_FIELD, role);
  }

  private ResultActions call(MockHttpServletRequestBuilder request, String token)
      throws Exception {
    if (token != null) {
      request.header("Authorization", support.bearer(token));
    }
    return mockMvc.perform(request);
  }
}
