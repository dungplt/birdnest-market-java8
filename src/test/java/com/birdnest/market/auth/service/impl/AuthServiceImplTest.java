package com.birdnest.market.auth.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.Role;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.auth.config.JwtProperties;
import com.birdnest.market.auth.config.ResetCodeProperties;
import com.birdnest.market.auth.dto.AccessTokenResponse;
import com.birdnest.market.auth.dto.LoginRequest;
import com.birdnest.market.auth.dto.ResetPasswordRequest;
import com.birdnest.market.auth.entity.PasswordResetCode;
import com.birdnest.market.auth.entity.RefreshToken;
import com.birdnest.market.auth.repository.PasswordResetCodeRepository;
import com.birdnest.market.auth.service.AuthService;
import com.birdnest.market.auth.service.JwtService;
import com.birdnest.market.auth.service.RefreshTokenService;
import com.birdnest.market.auth.service.ResetCodeSender;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;

/** Unit tests of the auth service with mocked repositories and token service. */
class AuthServiceImplTest {

  private static final String PHONE = "0912345678";
  private static final String NORMALIZED_PHONE = "+84912345678";
  private static final String PASSWORD = "Password#123";
  private static final String WRONG_PASSWORD = "Wrong#Password1";
  private static final String NEW_PASSWORD = "NewPassword#456";
  private static final String CODE = "654321";
  private static final String WRONG_CODE = "111111";
  private static final String ACCESS_TOKEN = "access-token";
  private static final String JTI_CLAIM = "jti";
  private static final String REFRESH_TOKEN = "refresh-token";
  private static final long USER_ID = 1L;
  private static final int BCRYPT_STRENGTH = 4;
  private static final int MAX_ATTEMPTS = 5;
  private static final int TWO_ATTEMPTS = 2;
  private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");
  private static final Duration ACCESS_TTL = Duration.ofHours(1);
  private static final Duration REFRESH_TTL = Duration.ofDays(7);
  private static final Duration CODE_TTL = Duration.ofMinutes(10);
  private static final UUID TOKEN_ID = UUID.fromString("5b1f0c7e-3a2d-4e8f-9c61-0d2b7a4e8f10");

  private final PasswordEncoder encoder = new BCryptPasswordEncoder(BCRYPT_STRENGTH);
  private AppUserRepository users;
  private PasswordResetCodeRepository codes;
  private RefreshTokenService refreshTokens;
  private JwtService jwtService;
  private ResetCodeSender sender;
  private AuthService service;

  @BeforeEach
  void setUp() {
    users = mock(AppUserRepository.class);
    codes = mock(PasswordResetCodeRepository.class);
    refreshTokens = mock(RefreshTokenService.class);
    jwtService = mock(JwtService.class);
    sender = mock(ResetCodeSender.class);
    JwtProperties jwtProperties = new JwtProperties();
    jwtProperties.setAccessTtl(ACCESS_TTL);
    jwtProperties.setRefreshTtl(REFRESH_TTL);
    ResetCodeProperties resetProperties = new ResetCodeProperties();
    resetProperties.setTtl(CODE_TTL);
    resetProperties.setMaxAttempts(MAX_ATTEMPTS);
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    service = new AuthServiceImpl(users, codes, refreshTokens, jwtService, jwtProperties,
        resetProperties, encoder, sender, clock);
  }

  @Test
  void loginChecksLockAfterPassword() {
    AppUser user = mock(AppUser.class);
    when(user.getId()).thenReturn(USER_ID);
    when(user.getPasswordHash()).thenReturn(encoder.encode(PASSWORD));
    when(user.isLocked()).thenReturn(true);
    when(users.findByPhone(NORMALIZED_PHONE)).thenReturn(Optional.of(user));

    BusinessException locked = assertThrows(BusinessException.class,
        () -> service.login(loginRequest(PASSWORD)));
    BusinessException wrong = assertThrows(BusinessException.class,
        () -> service.login(loginRequest(WRONG_PASSWORD)));

    assertEquals(ErrorCode.ACCOUNT_LOCKED, locked.getErrorCode());
    assertEquals(ErrorCode.INVALID_CREDENTIALS, wrong.getErrorCode());
    verify(refreshTokens, never()).issue(any());
  }

  @Test
  void refreshIssuesTokenWithCurrentRole() {
    Instant expiresAt = NOW.plus(REFRESH_TTL);
    Jwt jwt = Jwt.withTokenValue(REFRESH_TOKEN)
        .header("alg", "HS256")
        .subject(String.valueOf(USER_ID))
        .claim(JTI_CLAIM, TOKEN_ID.toString())
        .issuedAt(NOW)
        .expiresAt(expiresAt)
        .build();
    AppUser user = mock(AppUser.class);
    when(user.getId()).thenReturn(USER_ID);
    when(user.getRole()).thenReturn(Role.ADMIN);
    when(user.isLocked()).thenReturn(false);
    when(jwtService.parseRefreshToken(REFRESH_TOKEN)).thenReturn(jwt);
    when(refreshTokens.find(TOKEN_ID))
        .thenReturn(Optional.of(new RefreshToken(TOKEN_ID, USER_ID, expiresAt, NOW)));
    when(users.findById(USER_ID)).thenReturn(Optional.of(user));
    when(jwtService.createAccessToken(USER_ID, Role.ADMIN)).thenReturn(ACCESS_TOKEN);

    AccessTokenResponse response = service.refresh(REFRESH_TOKEN);

    assertEquals(ACCESS_TOKEN, response.getAccessToken());
    assertEquals(ACCESS_TTL.getSeconds(), response.getAccessExpiresIn());
    verify(jwtService).createAccessToken(USER_ID, Role.ADMIN);
  }

  @Test
  void forgotPasswordDoesNotSendForUnknownPhone() {
    when(users.findByPhone(NORMALIZED_PHONE)).thenReturn(Optional.empty());

    service.forgotPassword(PHONE);

    verifyNoInteractions(sender, codes);
  }

  @Test
  void resetPasswordCountsAttempts() {
    AppUser user = mock(AppUser.class);
    when(user.getId()).thenReturn(USER_ID);
    when(users.findByPhone(NORMALIZED_PHONE)).thenReturn(Optional.of(user));
    PasswordResetCode code =
        new PasswordResetCode(USER_ID, encoder.encode(CODE), NOW.plus(CODE_TTL), NOW);
    when(codes.findFirstByUserIdAndUsedAtIsNullOrderByIdDesc(USER_ID))
        .thenReturn(Optional.of(code));

    assertThrows(BusinessException.class, () -> service.resetPassword(resetRequest(WRONG_CODE)));
    assertEquals(1, code.getAttempts());
    assertThrows(BusinessException.class, () -> service.resetPassword(resetRequest(WRONG_CODE)));
    assertEquals(TWO_ATTEMPTS, code.getAttempts());

    service.resetPassword(resetRequest(CODE));

    assertEquals(TWO_ATTEMPTS, code.getAttempts());
    assertNotNull(code.getUsedAt());
    verify(refreshTokens).revokeAll(USER_ID);
  }

  private static LoginRequest loginRequest(String password) {
    LoginRequest request = new LoginRequest();
    request.setPhone(PHONE);
    request.setPassword(password);
    return request;
  }

  private static ResetPasswordRequest resetRequest(String code) {
    ResetPasswordRequest request = new ResetPasswordRequest();
    request.setPhone(PHONE);
    request.setCode(code);
    request.setNewPassword(NEW_PASSWORD);
    return request;
  }
}
