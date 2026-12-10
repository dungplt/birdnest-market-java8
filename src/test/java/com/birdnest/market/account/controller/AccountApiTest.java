package com.birdnest.market.account.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** API tests of endpoints 1, 7, 8, and 9: registration, own profile, and own password. */
class AccountApiTest extends PostgresTestBase {

  private static final String REGISTER_PATH = "/api/accounts/register";
  private static final String ME_PATH = "/api/accounts/me";
  private static final String PASSWORD_PATH = "/api/accounts/me/password";
  private static final String LOGIN_PATH = "/api/auth/login";
  private static final String REFRESH_PATH = "/api/auth/refresh";
  private static final String BAD_PREFIX_PHONE = "0112345678";
  private static final String BCRYPT_PREFIX = "$2";
  private static final String TEST_PASSWORD = "Password#123";
  private static final String NEW_PASSWORD = "NewPassword#456";
  private static final String WRONG_PASSWORD = "Wrong#Pass1";
  private static final String FULL_NAME = "Test Person";
  private static final String ADDRESS = "2 Test Avenue";
  private static final String NEW_NAME = "Renamed Person";
  private static final String NEW_ADDRESS = "3 New Road";
  private static final String REFRESH_TOKEN = "refreshToken";
  private static final String ACCESS_TOKEN = "accessToken";

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final MutableClock clock;
  private final ObjectMapper objectMapper;
  private final JdbcTemplate jdbcTemplate;
  private final PasswordEncoder passwordEncoder;

  @Autowired
  AccountApiTest(MockMvc mockMvc, ApiTestSupport support, MutableClock clock,
      ObjectMapper objectMapper, JdbcTemplate jdbcTemplate, PasswordEncoder passwordEncoder) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.clock = clock;
    this.objectMapper = objectMapper;
    this.jdbcTemplate = jdbcTemplate;
    this.passwordEncoder = passwordEncoder;
  }

  @BeforeEach
  void resetClock() {
    clock.reset();
  }

  @Test
  void registerCreatesUser() throws Exception {
    String phone = support.nextPhone();
    postJson(REGISTER_PATH, registerBody(phone, TEST_PASSWORD, FULL_NAME, ADDRESS))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").isNumber())
        .andExpect(jsonPath("$.phone").value(support.plus84(phone)))
        .andExpect(jsonPath("$.fullName").value(FULL_NAME))
        .andExpect(jsonPath("$.role").value("USER"))
        .andExpect(jsonPath("$.seller").value(false))
        .andExpect(jsonPath("$.locked").value(false));
  }

  @Test
  void registerAcceptsPlus84AndStoresE164() throws Exception {
    String phone = support.plus84(support.nextPhone());
    postJson(REGISTER_PATH, registerBody(phone, TEST_PASSWORD, FULL_NAME, ADDRESS))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.phone").value(phone));
    Integer stored = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM app_user WHERE phone = ?", Integer.class, phone);
    assertEquals(1, stored.intValue());
  }

  @Test
  void registerRejectsBadPrefix() throws Exception {
    postJson(REGISTER_PATH, registerBody(BAD_PREFIX_PHONE, TEST_PASSWORD, FULL_NAME, ADDRESS))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void registerRejectsShortPassword() throws Exception {
    String shortPassword = repeat('a', ValidationLimits.PASSWORD_MIN - 1);
    postJson(REGISTER_PATH,
        registerBody(support.nextPhone(), shortPassword, FULL_NAME, ADDRESS))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void registerRejectsLongPassword() throws Exception {
    String longPassword = repeat('a', ValidationLimits.PASSWORD_MAX + 1);
    postJson(REGISTER_PATH,
        registerBody(support.nextPhone(), longPassword, FULL_NAME, ADDRESS))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void registerRejectsBlankName() throws Exception {
    postJson(REGISTER_PATH, registerBody(support.nextPhone(), TEST_PASSWORD, " ", ADDRESS))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void registerRejectsBlankAddress() throws Exception {
    postJson(REGISTER_PATH, registerBody(support.nextPhone(), TEST_PASSWORD, FULL_NAME, ""))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void registerRejectsDuplicatePhone() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    postJson(REGISTER_PATH, registerBody(phone, TEST_PASSWORD, FULL_NAME, ADDRESS))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ACC-001"));
  }

  @Test
  void registerRejectsSamePhoneInOtherFormat() throws Exception {
    String localPhone = support.nextPhone();
    support.register(localPhone, TEST_PASSWORD);
    postJson(REGISTER_PATH,
        registerBody(support.plus84(localPhone), TEST_PASSWORD, FULL_NAME, ADDRESS))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ACC-001"));
  }

  @Test
  void registerStoresBcryptHash() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String hash = jdbcTemplate.queryForObject(
        "SELECT password_hash FROM app_user WHERE phone = ?", String.class,
        support.plus84(phone));
    assertTrue(hash.startsWith(BCRYPT_PREFIX));
    assertTrue(passwordEncoder.matches(TEST_PASSWORD, hash));
  }

  @Test
  void registerIgnoresRoleInBody() throws Exception {
    ObjectNode body = registerBody(support.nextPhone(), TEST_PASSWORD, FULL_NAME, ADDRESS)
        .put("role", "ADMIN")
        .put("seller", true)
        .put("locked", true);
    postJson(REGISTER_PATH, body)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.role").value("USER"))
        .andExpect(jsonPath("$.seller").value(false))
        .andExpect(jsonPath("$.locked").value(false));
  }

  @Test
  void getMeReturnsProfile() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String token = accessTokenOf(phone, TEST_PASSWORD);
    call(get(ME_PATH), token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.phone").value(support.plus84(phone)))
        .andExpect(jsonPath("$.role").value("USER"));
  }

  @Test
  void getMeRequiresLogin() throws Exception {
    call(get(ME_PATH), null)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
  }

  @Test
  void updateMeChangesNameAndAddress() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String token = accessTokenOf(phone, TEST_PASSWORD);
    ObjectNode body = objectMapper.createObjectNode()
        .put("fullName", NEW_NAME)
        .put("defaultAddress", NEW_ADDRESS);
    call(put(ME_PATH).contentType(MediaType.APPLICATION_JSON).content(body.toString()), token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fullName").value(NEW_NAME))
        .andExpect(jsonPath("$.defaultAddress").value(NEW_ADDRESS));
  }

  @Test
  void updateMeRejectsBlank() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String token = accessTokenOf(phone, TEST_PASSWORD);
    ObjectNode body = objectMapper.createObjectNode()
        .put("fullName", "")
        .put("defaultAddress", NEW_ADDRESS);
    call(put(ME_PATH).contentType(MediaType.APPLICATION_JSON).content(body.toString()), token)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void updateMeCannotChangePhoneOrRole() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String token = accessTokenOf(phone, TEST_PASSWORD);
    ObjectNode body = objectMapper.createObjectNode()
        .put("fullName", NEW_NAME)
        .put("defaultAddress", NEW_ADDRESS)
        .put("phone", support.nextPhone())
        .put("role", "ADMIN");
    call(put(ME_PATH).contentType(MediaType.APPLICATION_JSON).content(body.toString()), token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.phone").value(support.plus84(phone)))
        .andExpect(jsonPath("$.role").value("USER"));
  }

  @Test
  void changePasswordSucceeds() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String token = accessTokenOf(phone, TEST_PASSWORD);
    call(put(PASSWORD_PATH).contentType(MediaType.APPLICATION_JSON)
            .content(passwordBody(TEST_PASSWORD, NEW_PASSWORD).toString()), token)
        .andExpect(status().isNoContent());
    assertTrue(support.login(phone, NEW_PASSWORD).has(ACCESS_TOKEN));
  }

  @Test
  void changePasswordRejectsWrongOldPassword() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String token = accessTokenOf(phone, TEST_PASSWORD);
    call(put(PASSWORD_PATH).contentType(MediaType.APPLICATION_JSON)
            .content(passwordBody(WRONG_PASSWORD, NEW_PASSWORD).toString()), token)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("ACC-002"));
  }

  @Test
  void changePasswordRejectsShortNewPassword() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String token = accessTokenOf(phone, TEST_PASSWORD);
    String shortPassword = repeat('b', ValidationLimits.PASSWORD_MIN - 1);
    call(put(PASSWORD_PATH).contentType(MediaType.APPLICATION_JSON)
            .content(passwordBody(TEST_PASSWORD, shortPassword).toString()), token)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void changePasswordRevokesRefreshTokens() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    JsonNode tokens = support.login(phone, TEST_PASSWORD);
    String refreshToken = tokens.get(REFRESH_TOKEN).asText();
    String token = tokens.get(ACCESS_TOKEN).asText();
    call(put(PASSWORD_PATH).contentType(MediaType.APPLICATION_JSON)
            .content(passwordBody(TEST_PASSWORD, NEW_PASSWORD).toString()), token)
        .andExpect(status().isNoContent());
    ObjectNode refreshBody = objectMapper.createObjectNode().put(REFRESH_TOKEN, refreshToken);
    postJson(REFRESH_PATH, refreshBody)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-005"));
  }

  @Test
  void changePasswordRequiresLogin() throws Exception {
    call(put(PASSWORD_PATH).contentType(MediaType.APPLICATION_JSON)
            .content(passwordBody(TEST_PASSWORD, NEW_PASSWORD).toString()), null)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
  }

  private ObjectNode registerBody(String phone, String password, String name, String address) {
    return objectMapper.createObjectNode()
        .put("phone", phone)
        .put("password", password)
        .put("fullName", name)
        .put("defaultAddress", address);
  }

  private ObjectNode passwordBody(String oldPassword, String newPassword) {
    return objectMapper.createObjectNode()
        .put("oldPassword", oldPassword)
        .put("newPassword", newPassword);
  }

  private String accessTokenOf(String phone, String password) throws Exception {
    return support.login(phone, password).get(ACCESS_TOKEN).asText();
  }

  private ResultActions postJson(String path, ObjectNode body) throws Exception {
    return mockMvc.perform(post(path)
        .contentType(MediaType.APPLICATION_JSON)
        .content(body.toString()));
  }

  private ResultActions call(MockHttpServletRequestBuilder request, String token)
      throws Exception {
    if (token != null) {
      request.header(HttpHeaders.AUTHORIZATION, support.bearer(token));
    }
    return mockMvc.perform(request);
  }

  private static String repeat(char value, int count) {
    char[] chars = new char[count];
    Arrays.fill(chars, value);
    return new String(chars);
  }
}
