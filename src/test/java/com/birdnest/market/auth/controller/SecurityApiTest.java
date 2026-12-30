package com.birdnest.market.auth.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.account.service.AccountService;
import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.ErrorResponse;
import com.birdnest.market.common.GlobalExceptionHandler;
import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.listing.service.PromotionChangeService;
import com.birdnest.market.listing.service.PromotionService;
import com.birdnest.market.listing.service.TagService;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.Collections;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;

/** API tests of the security rules: which paths are open, and the 401 and 403 bodies. */
class SecurityApiTest extends PostgresTestBase {

  private static final String LOGIN_PATH = "/api/auth/login";
  private static final String FORGOT_PATH = "/api/auth/forgot-password";
  private static final String RESET_PATH = "/api/auth/reset-password";
  private static final String REGISTER_PATH = "/api/accounts/register";
  private static final String ME_PATH = "/api/accounts/me";
  private static final String ADMIN_USERS_PATH = "/api/admin/users";
  private static final String HEALTH_PATH = "/actuator/health";
  private static final String TEST_PASSWORD = "Password#123";
  private static final String EMPTY_JSON = "{}";
  private static final String JSON_CODE = "$.code";
  private static final String JSON_MESSAGE = "$.message";
  private static final String CODE_AUTH_001 = "AUTH-001";
  private static final String CODE_AUTH_002 = "AUTH-002";
  private static final String CODE_COM_001 = "COM-001";
  private static final String UNAUTHENTICATED_MESSAGE =
      "Login is required or the token is not valid.";
  private static final String FORBIDDEN_MESSAGE = "The role of this user cannot do this action.";
  private static final String ROLE_USER_AUTHORITY = "ROLE_USER";
  private static final String ACCESS_TOKEN_FIELD = "accessToken";
  private static final String REFRESH_TOKEN_FIELD = "refreshToken";
  private static final String FLIPPED_A = "A";
  private static final String FLIPPED_B = "B";
  private static final Duration PAST_ACCESS_TTL = Duration.ofHours(2);

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final MutableClock clock;
  private final AccountService accountService;
  private final GlobalExceptionHandler handler;
  private final TagService tagService;
  private final PromotionService promotionService;
  private final PromotionChangeService changeService;

  @Autowired
  SecurityApiTest(MockMvc mockMvc, ApiTestSupport support, MutableClock clock,
      AccountService accountService, GlobalExceptionHandler handler, TagService tagService,
      PromotionService promotionService, PromotionChangeService changeService) {
    this.changeService = changeService;
    this.mockMvc = mockMvc;
    this.support = support;
    this.clock = clock;
    this.accountService = accountService;
    this.handler = handler;
    this.tagService = tagService;
    this.promotionService = promotionService;
  }

  @BeforeEach
  void resetClock() {
    clock.reset();
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void openPathsNeedNoToken() throws Exception {
    String phone = support.nextPhone();
    mockMvc.perform(post(REGISTER_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content(registerBody(phone)))
        .andExpect(status().isCreated());
    mockMvc.perform(post(LOGIN_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content(loginBody(phone)))
        .andExpect(status().isOk());
    mockMvc.perform(post(FORGOT_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content(loginBody(phone)))
        .andExpect(status().isNoContent());
    mockMvc.perform(post(RESET_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content(EMPTY_JSON))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
  }

  @Test
  void protectedPathWithoutTokenReturns401() throws Exception {
    mockMvc.perform(get(ME_PATH))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void tamperedTokenReturns401() throws Exception {
    String token = accessTokenOfNewUser();

    mockMvc.perform(get(ME_PATH).header(HttpHeaders.AUTHORIZATION,
            support.bearer(tamper(token))))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void expiredAccessTokenReturns401() throws Exception {
    String token = accessTokenOfNewUser();
    clock.advance(PAST_ACCESS_TTL);

    mockMvc.perform(get(ME_PATH).header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void refreshTokenOnApiReturns401() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String refresh = support.login(phone, TEST_PASSWORD).get(REFRESH_TOKEN_FIELD).asText();

    mockMvc.perform(get(ME_PATH).header(HttpHeaders.AUTHORIZATION, support.bearer(refresh)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void userRoleOnAdminPathReturns403() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String token = support.login(phone, TEST_PASSWORD).get(ACCESS_TOKEN_FIELD).asText();

    mockMvc.perform(get(ADMIN_USERS_PATH).header(HttpHeaders.AUTHORIZATION,
            support.bearer(token)))
        .andExpect(status().isForbidden());
  }

  @Test
  void adminRoleOnAdminPathReturns200() throws Exception {
    String token = support.createAdmin().get(ACCESS_TOKEN_FIELD).asText();

    mockMvc.perform(get(ADMIN_USERS_PATH).header(HttpHeaders.AUTHORIZATION,
            support.bearer(token)))
        .andExpect(status().isOk());
  }

  @Test
  void errorBodyHasCodeAndMessage() throws Exception {
    mockMvc.perform(get(ME_PATH))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_001))
        .andExpect(jsonPath(JSON_MESSAGE).value(UNAUTHENTICATED_MESSAGE));
  }

  @Test
  void badTokenBodyHasCodeAndMessage() throws Exception {
    String token = accessTokenOfNewUser();

    mockMvc.perform(get(ME_PATH).header(HttpHeaders.AUTHORIZATION,
            support.bearer(tamper(token))))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_001))
        .andExpect(jsonPath(JSON_MESSAGE).value(UNAUTHENTICATED_MESSAGE));
  }

  @Test
  void preAuthorizeDenialReturns403Body() {
    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
        "user", null, Collections.singletonList(new SimpleGrantedAuthority(ROLE_USER_AUTHORITY))));

    AccessDeniedException denied = assertThrows(AccessDeniedException.class,
        () -> accountService.listUsers(null, null));
    ResponseEntity<ErrorResponse> response = handler.handleAccessDenied(denied);

    assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    assertEquals(CODE_AUTH_002, response.getBody().getCode());
    assertEquals(FORBIDDEN_MESSAGE, response.getBody().getMessage());
  }

  @Test
  void tagAndPromotionServicesRefuseUserRole() {
    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
        "user", null, Collections.singletonList(new SimpleGrantedAuthority(ROLE_USER_AUTHORITY))));

    assertThrows(AccessDeniedException.class, () -> tagService.listAll());
    assertThrows(AccessDeniedException.class, () -> tagService.create(null, null));
    assertThrows(AccessDeniedException.class, () -> tagService.update(null, null, null));
    assertThrows(AccessDeniedException.class, () -> promotionService.get(null));
    assertThrows(AccessDeniedException.class,
        () -> promotionService.update(null, null, null));
    assertThrows(AccessDeniedException.class,
        () -> changeService.list(null, null, null, null));
  }

  @Test
  void healthStaysOpen() throws Exception {
    mockMvc.perform(get(HEALTH_PATH))
        .andExpect(status().isOk());
  }

  private String accessTokenOfNewUser() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    return support.login(phone, TEST_PASSWORD).get(ACCESS_TOKEN_FIELD).asText();
  }

  private String registerBody(String phone) {
    return "{\"phone\":\"" + phone + "\",\"password\":\"" + TEST_PASSWORD
        + "\",\"fullName\":\"Open Path\",\"defaultAddress\":\"1 Test Street\"}";
  }

  private String loginBody(String phone) {
    return "{\"phone\":\"" + phone + "\",\"password\":\"" + TEST_PASSWORD + "\"}";
  }

  /** Flips the first character of the signature, so the signature no longer matches. */
  private static String tamper(String token) {
    int signatureStart = token.lastIndexOf('.') + 1;
    String first = token.substring(signatureStart, signatureStart + 1);
    String replacement = FLIPPED_A.equals(first) ? FLIPPED_B : FLIPPED_A;
    return token.substring(0, signatureStart) + replacement
        + token.substring(signatureStart + 1);
  }
}
