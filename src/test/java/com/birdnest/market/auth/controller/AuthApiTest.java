package com.birdnest.market.auth.controller;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.auth.service.JwtService;
import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.CapturingResetCodeSender;
import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** API tests of the auth endpoints: login, refresh, logout, forgot and reset password. */
class AuthApiTest extends PostgresTestBase {

  private static final String LOGIN_PATH = "/api/auth/login";
  private static final String REFRESH_PATH = "/api/auth/refresh";
  private static final String LOGOUT_PATH = "/api/auth/logout";
  private static final String FORGOT_PATH = "/api/auth/forgot-password";
  private static final String RESET_PATH = "/api/auth/reset-password";
  private static final String ME_PATH = "/api/accounts/me";
  private static final String ADMIN_USERS_PATH = "/api/admin/users";
  private static final String ADMIN_LOCK_PATH = "/api/admin/users/{id}/lock";
  private static final String ADMIN_ROLE_PATH = "/api/admin/users/{id}/role";
  private static final String ROLE_ADMIN = "ADMIN";
  private static final String TOKEN_TYPE_BEARER = "Bearer";
  private static final String TEST_PASSWORD = "Password#123";
  private static final String NEW_PASSWORD = "NewPassword#456";
  private static final String WRONG_PASSWORD = "Wrong#Password1";
  private static final String SHORT_PASSWORD = "short";
  private static final String LANDLINE_PHONE = "0212345678";
  private static final String GARBAGE_TOKEN = "abc.def.ghi";
  private static final String MALFORMED_JSON = "{bad";
  private static final String EMPTY_JSON = "{}";
  private static final String CODE_NOT_SIX_DIGITS = "12345";
  private static final String WRONG_CODE_A = "000000";
  private static final String WRONG_CODE_B = "111111";
  private static final String ACCESS_TOKEN_FIELD = "accessToken";
  private static final String REFRESH_TOKEN_FIELD = "refreshToken";
  private static final String JSON_CODE = "$.code";
  private static final String JSON_ACCESS_TOKEN = "$.accessToken";
  private static final String JSON_REFRESH_TOKEN = "$.refreshToken";
  private static final String JSON_TOKEN_TYPE = "$.tokenType";
  private static final String JSON_ACCESS_EXPIRES = "$.accessExpiresIn";
  private static final String JSON_REFRESH_EXPIRES = "$.refreshExpiresIn";
  private static final String CODE_AUTH_001 = "AUTH-001";
  private static final String CODE_AUTH_003 = "AUTH-003";
  private static final String CODE_AUTH_004 = "AUTH-004";
  private static final String CODE_AUTH_005 = "AUTH-005";
  private static final String CODE_AUTH_006 = "AUTH-006";
  private static final String CODE_COM_001 = "COM-001";
  private static final String CODE_COM_002 = "COM-002";
  private static final long ACCESS_TTL_SECONDS = 3600L;
  private static final long REFRESH_TTL_SECONDS = 604800L;
  private static final Duration REFRESH_TTL = Duration.ofDays(7);
  private static final Duration PAST_REFRESH_TTL = Duration.ofDays(8);
  private static final Duration PAST_ACCESS_TTL = Duration.ofHours(2);
  private static final Duration PAST_CODE_TTL = Duration.ofMinutes(11);
  private static final int MAX_ATTEMPTS = 5;
  private static final int CODE_RETRIES = 5;
  private static final int PAIR_SIZE = 2;

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final MutableClock clock;
  private final CapturingResetCodeSender sender;
  private final JwtService jwtService;
  private final ObjectMapper objectMapper;

  @Autowired
  AuthApiTest(MockMvc mockMvc, ApiTestSupport support, MutableClock clock,
      CapturingResetCodeSender sender, JwtService jwtService, ObjectMapper objectMapper) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.clock = clock;
    this.sender = sender;
    this.jwtService = jwtService;
    this.objectMapper = objectMapper;
  }

  @BeforeEach
  void resetClock() {
    clock.reset();
  }

  @Test
  void loginReturnsTokens() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);

    mockMvc.perform(postJson(LOGIN_PATH, json("phone", phone, "password", TEST_PASSWORD)))
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_ACCESS_TOKEN).isNotEmpty())
        .andExpect(jsonPath(JSON_REFRESH_TOKEN).isNotEmpty())
        .andExpect(jsonPath(JSON_TOKEN_TYPE).value(TOKEN_TYPE_BEARER))
        .andExpect(jsonPath(JSON_ACCESS_EXPIRES).value(ACCESS_TTL_SECONDS))
        .andExpect(jsonPath(JSON_REFRESH_EXPIRES).value(REFRESH_TTL_SECONDS));
  }

  @Test
  void loginAcceptsPlus84Phone() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);

    mockMvc.perform(postJson(LOGIN_PATH,
            json("phone", support.plus84(phone), "password", TEST_PASSWORD)))
        .andExpect(status().isOk());
  }

  @Test
  void loginRejectsBadPhoneFormat() throws Exception {
    mockMvc.perform(postJson(LOGIN_PATH, json("phone", LANDLINE_PHONE, "password", TEST_PASSWORD)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
  }

  @Test
  void loginRejectsBlankPassword() throws Exception {
    mockMvc.perform(postJson(LOGIN_PATH, json("phone", support.nextPhone(), "password", "")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
  }

  @Test
  void loginRejectsWrongPassword() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);

    mockMvc.perform(postJson(LOGIN_PATH, json("phone", phone, "password", WRONG_PASSWORD)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_003));
  }

  @Test
  void loginRejectsUnknownPhone() throws Exception {
    mockMvc.perform(postJson(LOGIN_PATH,
            json("phone", support.nextPhone(), "password", TEST_PASSWORD)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_003));
  }

  @Test
  void loginRejectsLockedUser() throws Exception {
    String phone = support.nextPhone();
    JsonNode user = support.register(phone, TEST_PASSWORD);
    lock(user.get("id").asLong());

    mockMvc.perform(postJson(LOGIN_PATH, json("phone", phone, "password", TEST_PASSWORD)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_004));
  }

  @Test
  void refreshReturnsNewAccessToken() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String refreshToken = refreshTokenOf(phone);

    mockMvc.perform(postJson(REFRESH_PATH, json(REFRESH_TOKEN_FIELD, refreshToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_ACCESS_TOKEN).isNotEmpty())
        .andExpect(jsonPath(JSON_TOKEN_TYPE).value(TOKEN_TYPE_BEARER))
        .andExpect(jsonPath(JSON_ACCESS_EXPIRES).value(ACCESS_TTL_SECONDS));
  }

  @Test
  void refreshReadsCurrentRole() throws Exception {
    String adminToken = support.createAdmin().get(ACCESS_TOKEN_FIELD).asText();
    String phone = support.nextPhone();
    JsonNode user = support.register(phone, TEST_PASSWORD);
    JsonNode tokens = support.login(phone, TEST_PASSWORD);
    String oldAccess = tokens.get(ACCESS_TOKEN_FIELD).asText();
    String refresh = tokens.get(REFRESH_TOKEN_FIELD).asText();
    changeRole(adminToken, user.get("id").asLong(), ROLE_ADMIN);

    String body = mockMvc.perform(postJson(REFRESH_PATH, json(REFRESH_TOKEN_FIELD, refresh)))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    String newAccess = objectMapper.readTree(body).get(ACCESS_TOKEN_FIELD).asText();

    mockMvc.perform(get(ADMIN_USERS_PATH).header(HttpHeaders.AUTHORIZATION,
            support.bearer(oldAccess)))
        .andExpect(status().isForbidden());
    mockMvc.perform(get(ADMIN_USERS_PATH).header(HttpHeaders.AUTHORIZATION,
            support.bearer(newAccess)))
        .andExpect(status().isOk());
  }

  @Test
  void refreshRejectsMissingToken() throws Exception {
    mockMvc.perform(postJson(REFRESH_PATH, EMPTY_JSON))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
  }

  @Test
  void refreshRejectsGarbageToken() throws Exception {
    mockMvc.perform(postJson(REFRESH_PATH, json(REFRESH_TOKEN_FIELD, GARBAGE_TOKEN)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_005));
  }

  @Test
  void refreshRejectsAccessTokenAsRefresh() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String accessToken = support.login(phone, TEST_PASSWORD).get(ACCESS_TOKEN_FIELD).asText();

    mockMvc.perform(postJson(REFRESH_PATH, json(REFRESH_TOKEN_FIELD, accessToken)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_005));
  }

  @Test
  void refreshRejectsExpiredToken() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String refreshToken = refreshTokenOf(phone);
    clock.advance(PAST_REFRESH_TTL);

    mockMvc.perform(postJson(REFRESH_PATH, json(REFRESH_TOKEN_FIELD, refreshToken)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_005));
  }

  @Test
  void refreshRejectsRevokedToken() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    JsonNode tokens = support.login(phone, TEST_PASSWORD);
    logout(tokens.get(ACCESS_TOKEN_FIELD).asText(), tokens.get(REFRESH_TOKEN_FIELD).asText());

    mockMvc.perform(postJson(REFRESH_PATH,
            json(REFRESH_TOKEN_FIELD, tokens.get(REFRESH_TOKEN_FIELD).asText())))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_005));
  }

  @Test
  void refreshRejectsLockedUser() throws Exception {
    String phone = support.nextPhone();
    JsonNode user = support.register(phone, TEST_PASSWORD);
    String refreshToken = refreshTokenOf(phone);
    lock(user.get("id").asLong());

    mockMvc.perform(postJson(REFRESH_PATH, json(REFRESH_TOKEN_FIELD, refreshToken)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_004));
  }

  @Test
  void logoutRevokesRefreshToken() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    JsonNode tokens = support.login(phone, TEST_PASSWORD);
    String refresh = tokens.get(REFRESH_TOKEN_FIELD).asText();

    logout(tokens.get(ACCESS_TOKEN_FIELD).asText(), refresh);

    mockMvc.perform(postJson(REFRESH_PATH, json(REFRESH_TOKEN_FIELD, refresh)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_005));
  }

  @Test
  void logoutTwiceReturnsNoContent() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    JsonNode tokens = support.login(phone, TEST_PASSWORD);
    String access = tokens.get(ACCESS_TOKEN_FIELD).asText();
    String refresh = tokens.get(REFRESH_TOKEN_FIELD).asText();

    logout(access, refresh);
    logout(access, refresh);
  }

  @Test
  void logoutRequiresAccessToken() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String refresh = support.login(phone, TEST_PASSWORD).get(REFRESH_TOKEN_FIELD).asText();

    mockMvc.perform(postJson(LOGOUT_PATH, json(REFRESH_TOKEN_FIELD, refresh)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_001));
  }

  @Test
  void logoutRejectsMissingRefreshToken() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String access = support.login(phone, TEST_PASSWORD).get(ACCESS_TOKEN_FIELD).asText();

    mockMvc.perform(postJson(LOGOUT_PATH, EMPTY_JSON)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(access)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
  }

  @Test
  void logoutRejectsUnknownRefreshToken() throws Exception {
    String phone = support.nextPhone();
    JsonNode user = support.register(phone, TEST_PASSWORD);
    String access = support.login(phone, TEST_PASSWORD).get(ACCESS_TOKEN_FIELD).asText();
    Instant now = Instant.now();
    String unknown = jwtService.createRefreshToken(user.get("id").asLong(), UUID.randomUUID(),
        now, now.plus(REFRESH_TTL));

    mockMvc.perform(postJson(LOGOUT_PATH, json(REFRESH_TOKEN_FIELD, unknown))
            .header(HttpHeaders.AUTHORIZATION, support.bearer(access)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_005));
  }

  @Test
  void logoutRejectsOtherUsersToken() throws Exception {
    String ownerPhone = support.nextPhone();
    support.register(ownerPhone, TEST_PASSWORD);
    String ownerRefresh = support.login(ownerPhone, TEST_PASSWORD)
        .get(REFRESH_TOKEN_FIELD).asText();
    String otherPhone = support.nextPhone();
    support.register(otherPhone, TEST_PASSWORD);
    String otherAccess = support.login(otherPhone, TEST_PASSWORD)
        .get(ACCESS_TOKEN_FIELD).asText();

    mockMvc.perform(postJson(LOGOUT_PATH, json(REFRESH_TOKEN_FIELD, ownerRefresh))
            .header(HttpHeaders.AUTHORIZATION, support.bearer(otherAccess)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_005));
  }

  @Test
  void forgotPasswordUnknownPhoneReturnsNoContent() throws Exception {
    String phone = support.nextPhone();

    forgot(phone);

    assertNull(sender.lastCode(support.plus84(phone)));
  }

  @Test
  void forgotPasswordRejectsBadPhone() throws Exception {
    mockMvc.perform(postJson(FORGOT_PATH, json("phone", LANDLINE_PHONE)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
  }

  @Test
  void forgotPasswordLockedUserSendsNothing() throws Exception {
    String phone = support.nextPhone();
    JsonNode user = support.register(phone, TEST_PASSWORD);
    lock(user.get("id").asLong());

    forgot(phone);

    assertNull(sender.lastCode(support.plus84(phone)));
  }

  @Test
  void forgotPasswordNewCodeKillsOldCode() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String oldCode = requestCode(phone);
    String newCode = requestNewCodeDifferentFrom(phone, oldCode);

    mockMvc.perform(postJson(RESET_PATH, resetBody(phone, oldCode, NEW_PASSWORD)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_006));
    mockMvc.perform(postJson(RESET_PATH, resetBody(phone, newCode, NEW_PASSWORD)))
        .andExpect(status().isNoContent());
  }

  @Test
  void resetPasswordSucceeds() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String code = requestCode(phone);

    mockMvc.perform(postJson(RESET_PATH, resetBody(phone, code, NEW_PASSWORD)))
        .andExpect(status().isNoContent());
    mockMvc.perform(postJson(LOGIN_PATH, json("phone", phone, "password", NEW_PASSWORD)))
        .andExpect(status().isOk());
  }

  @Test
  void resetPasswordRejectsWrongCode() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String code = requestCode(phone);

    mockMvc.perform(postJson(RESET_PATH,
            resetBody(phone, wrongCode(code), NEW_PASSWORD)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_006));
  }

  @Test
  void resetPasswordRejectsExpiredCode() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String code = requestCode(phone);
    clock.advance(PAST_CODE_TTL);

    mockMvc.perform(postJson(RESET_PATH, resetBody(phone, code, NEW_PASSWORD)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_006));
  }

  @Test
  void resetPasswordRejectsUsedCode() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String code = requestCode(phone);
    mockMvc.perform(postJson(RESET_PATH, resetBody(phone, code, NEW_PASSWORD)))
        .andExpect(status().isNoContent());

    mockMvc.perform(postJson(RESET_PATH, resetBody(phone, code, NEW_PASSWORD)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_006));
  }

  @Test
  void resetPasswordStopsAfterMaxAttempts() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String code = requestCode(phone);
    String wrong = wrongCode(code);
    for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
      mockMvc.perform(postJson(RESET_PATH, resetBody(phone, wrong, NEW_PASSWORD)))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_006));
    }

    mockMvc.perform(postJson(RESET_PATH, resetBody(phone, code, NEW_PASSWORD)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_006));
  }

  @Test
  void resetPasswordRejectsShortPassword() throws Exception {
    mockMvc.perform(postJson(RESET_PATH,
            resetBody(support.nextPhone(), WRONG_CODE_A, SHORT_PASSWORD)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
  }

  @Test
  void resetPasswordRejectsCodeNotSixDigits() throws Exception {
    mockMvc.perform(postJson(RESET_PATH,
            resetBody(support.nextPhone(), CODE_NOT_SIX_DIGITS, NEW_PASSWORD)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
  }

  @Test
  void resetPasswordRevokesRefreshTokens() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String oldRefresh = refreshTokenOf(phone);
    String code = requestCode(phone);

    mockMvc.perform(postJson(RESET_PATH, resetBody(phone, code, NEW_PASSWORD)))
        .andExpect(status().isNoContent());

    mockMvc.perform(postJson(REFRESH_PATH, json(REFRESH_TOKEN_FIELD, oldRefresh)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_005));
  }

  @Test
  void malformedJsonReturnsMalformedRequest() throws Exception {
    mockMvc.perform(postJson(LOGIN_PATH, MALFORMED_JSON))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_002));
  }

  private MockHttpServletRequestBuilder postJson(String path, String body) {
    return post(path).contentType(MediaType.APPLICATION_JSON).content(body);
  }

  /** Builds a flat JSON object from key and value pairs. */
  private String json(String... keysAndValues) {
    ObjectNode node = objectMapper.createObjectNode();
    for (int i = 0; i < keysAndValues.length; i += PAIR_SIZE) {
      node.put(keysAndValues[i], keysAndValues[i + 1]);
    }
    return node.toString();
  }

  private String resetBody(String phone, String code, String newPassword) {
    return json("phone", phone, "code", code, "newPassword", newPassword);
  }

  private String refreshTokenOf(String phone) throws Exception {
    return support.login(phone, TEST_PASSWORD).get(REFRESH_TOKEN_FIELD).asText();
  }

  private void forgot(String phone) throws Exception {
    mockMvc.perform(postJson(FORGOT_PATH, json("phone", phone)))
        .andExpect(status().isNoContent());
  }

  private String requestCode(String phone) throws Exception {
    forgot(phone);
    return sender.lastCode(support.plus84(phone));
  }

  private String requestNewCodeDifferentFrom(String phone, String oldCode) throws Exception {
    String code = requestCode(phone);
    for (int i = 0; i < CODE_RETRIES && code.equals(oldCode); i++) {
      code = requestCode(phone);
    }
    return code;
  }

  private static String wrongCode(String right) {
    return WRONG_CODE_A.equals(right) ? WRONG_CODE_B : WRONG_CODE_A;
  }

  private void logout(String access, String refresh) throws Exception {
    mockMvc.perform(postJson(LOGOUT_PATH, json(REFRESH_TOKEN_FIELD, refresh))
            .header(HttpHeaders.AUTHORIZATION, support.bearer(access)))
        .andExpect(status().isNoContent());
  }

  private void lock(long userId) throws Exception {
    String adminToken = support.createAdmin().get(ACCESS_TOKEN_FIELD).asText();
    mockMvc.perform(post(ADMIN_LOCK_PATH, userId)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(adminToken)))
        .andExpect(status().isOk());
  }

  private void changeRole(String adminToken, long userId, String role) throws Exception {
    mockMvc.perform(put(ADMIN_ROLE_PATH, userId)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(adminToken))
            .contentType(MediaType.APPLICATION_JSON)
            .content(json("role", role)))
        .andExpect(status().isOk());
  }

}
