package com.birdnest.market.auth.service.impl;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.auth.config.JwtProperties;
import com.birdnest.market.auth.config.ResetCodeProperties;
import com.birdnest.market.auth.dto.AccessTokenResponse;
import com.birdnest.market.auth.dto.LoginRequest;
import com.birdnest.market.auth.dto.ResetPasswordRequest;
import com.birdnest.market.auth.dto.TokenResponse;
import com.birdnest.market.auth.entity.PasswordResetCode;
import com.birdnest.market.auth.entity.RefreshToken;
import com.birdnest.market.auth.repository.PasswordResetCodeRepository;
import com.birdnest.market.auth.service.AuthService;
import com.birdnest.market.auth.service.JwtService;
import com.birdnest.market.auth.service.RefreshTokenService;
import com.birdnest.market.auth.service.ResetCodeSender;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.PhoneNumbers;
import com.birdnest.market.common.ValidationLimits;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Login, refresh, logout, and the forgot and reset password steps. */
@Service
public class AuthServiceImpl implements AuthService {

  private static final String TOKEN_TYPE = "Bearer";
  private static final int CODE_RANGE = 1_000_000;
  private static final SecureRandom RANDOM = new SecureRandom();

  private final AppUserRepository users;
  private final PasswordResetCodeRepository codes;
  private final RefreshTokenService refreshTokens;
  private final JwtService jwtService;
  private final JwtProperties jwtProperties;
  private final ResetCodeProperties resetProperties;
  private final PasswordEncoder passwordEncoder;
  private final ResetCodeSender resetCodeSender;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param users data access for users
   * @param codes data access for reset codes
   * @param refreshTokens creates and revokes refresh tokens
   * @param jwtService creates access tokens and checks refresh tokens
   * @param jwtProperties token lifetimes
   * @param resetProperties reset code lifetime and attempt limit
   * @param passwordEncoder hashes passwords and reset codes
   * @param resetCodeSender delivers reset codes
   * @param clock the clock for all times
   */
  public AuthServiceImpl(AppUserRepository users, PasswordResetCodeRepository codes,
      RefreshTokenService refreshTokens, JwtService jwtService, JwtProperties jwtProperties,
      ResetCodeProperties resetProperties, PasswordEncoder passwordEncoder,
      ResetCodeSender resetCodeSender, Clock clock) {
    this.users = users;
    this.codes = codes;
    this.refreshTokens = refreshTokens;
    this.jwtService = jwtService;
    this.jwtProperties = jwtProperties;
    this.resetProperties = resetProperties;
    this.passwordEncoder = passwordEncoder;
    this.resetCodeSender = resetCodeSender;
    this.clock = clock;
  }

  /**
   * Checks the phone and password of a user and issues new tokens.
   *
   * @param request the phone and password
   * @return the access and refresh tokens
   */
  @Transactional
  @Override
  public TokenResponse login(LoginRequest request) {
    AppUser user = users.findByPhone(PhoneNumbers.normalize(request.getPhone()))
        .orElseThrow(AuthServiceImpl::invalidCredentials);
    if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
      throw invalidCredentials();
    }
    if (user.isLocked()) {
      throw new BusinessException(ErrorCode.ACCOUNT_LOCKED);
    }
    String refreshToken = refreshTokens.issue(user.getId());
    String accessToken = jwtService.createAccessToken(user.getId(), user.getRole());
    return new TokenResponse(accessToken, refreshToken, TOKEN_TYPE,
        jwtProperties.getAccessTtl().getSeconds(), jwtProperties.getRefreshTtl().getSeconds());
  }

  /**
   * Issues a new access token. The role is read from the database now.
   *
   * @param refreshToken the refresh token text
   * @return the new access token
   */
  @Transactional
  @Override
  public AccessTokenResponse refresh(String refreshToken) {
    Jwt jwt = parseRefreshToken(refreshToken);
    RefreshToken row = refreshTokens.find(refreshTokenId(jwt))
        .orElseThrow(AuthServiceImpl::invalidRefresh);
    if (row.getRevokedAt() != null || !row.getExpiresAt().isAfter(Instant.now(clock))) {
      throw invalidRefresh();
    }
    AppUser user = users.findById(row.getUserId()).orElseThrow(AuthServiceImpl::invalidRefresh);
    if (user.isLocked()) {
      throw new BusinessException(ErrorCode.ACCOUNT_LOCKED);
    }
    String accessToken = jwtService.createAccessToken(user.getId(), user.getRole());
    return new AccessTokenResponse(accessToken, TOKEN_TYPE,
        jwtProperties.getAccessTtl().getSeconds());
  }

  /**
   * Revokes a refresh token of the caller. A token that is already revoked is accepted.
   *
   * @param callerId the subject of the caller's access token
   * @param refreshToken the refresh token text
   */
  @Transactional
  @Override
  public void logout(String callerId, String refreshToken) {
    Jwt jwt = parseRefreshToken(refreshToken);
    RefreshToken row = refreshTokens.find(refreshTokenId(jwt))
        .filter(token -> String.valueOf(token.getUserId()).equals(callerId))
        .orElseThrow(AuthServiceImpl::invalidRefresh);
    refreshTokens.revoke(row);
  }

  /**
   * Sends a reset code to an unlocked user. It does nothing for other phones, so the caller
   * cannot tell which phones exist.
   *
   * @param phone the phone of the user
   */
  @Transactional
  @Override
  public void forgotPassword(String phone) {
    String normalized = PhoneNumbers.normalize(phone);
    users.findByPhone(normalized)
        .filter(user -> !user.isLocked())
        .ifPresent(user -> issueResetCode(user, normalized));
  }

  /**
   * Sets a new password when the reset code is right. A wrong code counts as an attempt. The
   * attempt is kept even though the request fails.
   *
   * @param request the phone, code, and new password
   */
  @Transactional(noRollbackFor = BusinessException.class)
  @Override
  public void resetPassword(ResetPasswordRequest request) {
    Instant now = Instant.now(clock);
    AppUser user = users.findByPhone(PhoneNumbers.normalize(request.getPhone()))
        .orElseThrow(AuthServiceImpl::invalidResetCode);
    PasswordResetCode code = codes.findFirstByUserIdAndUsedAtIsNullOrderByIdDesc(user.getId())
        .orElseThrow(AuthServiceImpl::invalidResetCode);
    if (!code.getExpiresAt().isAfter(now)
        || code.getAttempts() >= resetProperties.getMaxAttempts()) {
      throw invalidResetCode();
    }
    if (!passwordEncoder.matches(request.getCode(), code.getCodeHash())) {
      code.setAttempts(code.getAttempts() + 1);
      throw invalidResetCode();
    }
    code.setUsedAt(now);
    user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
    user.setUpdatedAt(now);
    refreshTokens.revokeAll(user.getId());
  }

  private void issueResetCode(AppUser user, String phone) {
    Instant now = Instant.now(clock);
    for (PasswordResetCode old : codes.findByUserIdAndUsedAtIsNull(user.getId())) {
      old.setUsedAt(now);
    }
    String code = newCode();
    codes.save(new PasswordResetCode(user.getId(), passwordEncoder.encode(code),
        now.plus(resetProperties.getTtl()), now));
    resetCodeSender.send(phone, code);
  }

  private static String newCode() {
    int number = RANDOM.nextInt(CODE_RANGE);
    return String.format("%0" + ValidationLimits.CODE_LENGTH + "d", number);
  }

  private Jwt parseRefreshToken(String token) {
    try {
      return jwtService.parseRefreshToken(token);
    } catch (JwtException ex) {
      // The token is not ours, expired, or of the wrong type. The caller sees one error.
      throw invalidRefresh();
    }
  }

  private static UUID refreshTokenId(Jwt jwt) {
    try {
      return UUID.fromString(jwt.getId());
    } catch (IllegalArgumentException ex) {
      // The jti claim is not a UUID. The caller sees one error.
      throw invalidRefresh();
    }
  }

  private static BusinessException invalidCredentials() {
    return new BusinessException(ErrorCode.INVALID_CREDENTIALS);
  }

  private static BusinessException invalidRefresh() {
    return new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
  }

  private static BusinessException invalidResetCode() {
    return new BusinessException(ErrorCode.INVALID_RESET_CODE);
  }
}
