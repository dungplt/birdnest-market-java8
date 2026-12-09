package com.birdnest.market.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.auth.repository.PasswordResetCodeRepository;
import com.birdnest.market.auth.repository.RefreshTokenRepository;
import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.CapturingResetCodeSender;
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
import org.springframework.test.web.servlet.ResultActions;

/** Flow test of flow 2: forgot password, a wrong code, the right code, and a login. */
class PasswordResetFlowTest extends PostgresTestBase {

  private static final String OLD_PASSWORD = "Password#123";
  private static final String NEW_PASSWORD = "NewPassword#456";
  private static final String FULL_NAME = "Reset User";
  private static final String ADDRESS = "3 Reset Street";
  private static final String REGISTER_PATH = "/api/accounts/register";
  private static final String FORGOT_PATH = "/api/auth/forgot-password";
  private static final String RESET_PATH = "/api/auth/reset-password";
  private static final String LOGIN_PATH = "/api/auth/login";
  private static final String REFRESH_PATH = "/api/auth/refresh";
  private static final int DECIMAL_BASE = 10;

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final MutableClock clock;
  private final ObjectMapper objectMapper;
  private final CapturingResetCodeSender sender;
  private final PasswordResetCodeRepository codes;
  private final RefreshTokenRepository refreshTokens;

  @Autowired
  PasswordResetFlowTest(MockMvc mockMvc, ApiTestSupport support, MutableClock clock,
      ObjectMapper objectMapper, CapturingResetCodeSender sender,
      PasswordResetCodeRepository codes, RefreshTokenRepository refreshTokens) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.clock = clock;
    this.objectMapper = objectMapper;
    this.sender = sender;
    this.codes = codes;
    this.refreshTokens = refreshTokens;
  }

  @BeforeEach
  void resetClock() {
    clock.reset();
  }

  @Test
  void forgotAndResetPasswordFlow() throws Exception {
    String phone = support.nextPhone();
    String plus84 = support.plus84(phone);
    long userId = register(phone);
    final String oldRefreshToken = support.login(phone, OLD_PASSWORD).get("refreshToken").asText();

    // 1. Forgot password: 204, one unused code with a hash, and the code is sent to the phone.
    send(FORGOT_PATH, body("phone", phone)).andExpect(status().isNoContent());
    assertEquals(1, codes.findByUserIdAndUsedAtIsNull(userId).size());
    String code = sender.lastCode(plus84);
    assertNotNull(code);
    assertEquals(ValidationLimits.CODE_LENGTH, code.length());

    // 2. Reset with a wrong code: 400 AUTH-006, and the attempt count of the code goes to 1.
    send(RESET_PATH, resetBody(phone, wrongCode(code), NEW_PASSWORD))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("AUTH-006"));
    assertEquals(1, codes.findByUserIdAndUsedAtIsNull(userId).get(0).getAttempts());

    // 3. Reset with the right code: 204, the code is used, and the refresh tokens are revoked.
    send(RESET_PATH, resetBody(phone, code, NEW_PASSWORD)).andExpect(status().isNoContent());
    assertTrue(codes.findByUserIdAndUsedAtIsNull(userId).isEmpty());
    assertTrue(refreshTokens.findByUserIdAndRevokedAtIsNull(userId).isEmpty());
    send(REFRESH_PATH, refreshBody(oldRefreshToken))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-005"));

    // 4. The reused code gives AUTH-006 and does not change the password again.
    send(RESET_PATH, resetBody(phone, code, NEW_PASSWORD))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("AUTH-006"));

    // 5. Login with the old password: 401 AUTH-003.
    send(LOGIN_PATH, loginBody(phone, OLD_PASSWORD))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-003"));

    // 6. Login with the new password: 200 with tokens.
    JsonNode tokens = support.login(phone, NEW_PASSWORD);
    assertNotNull(tokens.get("accessToken"));
    assertNotNull(tokens.get("refreshToken"));
    assertEquals(1, refreshTokens.findByUserIdAndRevokedAtIsNull(userId).size());
  }

  /** Registers a user and returns its ID. */
  private long register(String phone) throws Exception {
    JsonNode profile = support.register(phone, OLD_PASSWORD);
    return profile.get("id").asLong();
  }

  private ResultActions send(String path, ObjectNode body) throws Exception {
    return mockMvc.perform(post(path)
        .contentType(MediaType.APPLICATION_JSON)
        .content(body.toString()));
  }

  private ObjectNode body(String name, String value) {
    return objectMapper.createObjectNode().put(name, value);
  }

  private ObjectNode loginBody(String phone, String password) {
    return objectMapper.createObjectNode().put("phone", phone).put("password", password);
  }

  private ObjectNode refreshBody(String refreshToken) {
    return objectMapper.createObjectNode().put("refreshToken", refreshToken);
  }

  private ObjectNode resetBody(String phone, String code, String newPassword) {
    return objectMapper.createObjectNode()
        .put("phone", phone)
        .put("code", code)
        .put("newPassword", newPassword);
  }

  /** Returns a code of the same length that differs from the real code in its last digit. */
  private static String wrongCode(String code) {
    int last = code.charAt(code.length() - 1) - '0';
    return code.substring(0, code.length() - 1) + (last + 1) % DECIMAL_BASE;
  }
}
