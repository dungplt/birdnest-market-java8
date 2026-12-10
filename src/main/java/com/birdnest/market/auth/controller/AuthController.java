package com.birdnest.market.auth.controller;

import com.birdnest.market.auth.dto.AccessTokenResponse;
import com.birdnest.market.auth.dto.ForgotPasswordRequest;
import com.birdnest.market.auth.dto.LoginRequest;
import com.birdnest.market.auth.dto.RefreshRequest;
import com.birdnest.market.auth.dto.ResetPasswordRequest;
import com.birdnest.market.auth.dto.TokenResponse;
import com.birdnest.market.auth.service.AuthService;
import javax.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints of login, refresh, logout, and the password reset. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private final AuthService authService;

  /**
   * Creates the controller.
   *
   * @param authService the auth logic
   */
  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  /**
   * Logs in with a phone and password.
   *
   * @param request the phone and password
   * @return the access and refresh tokens
   */
  @PostMapping("/login")
  public TokenResponse login(@Valid @RequestBody LoginRequest request) {
    return authService.login(request);
  }

  /**
   * Issues a new access token from a refresh token.
   *
   * @param request the refresh token
   * @return the new access token
   */
  @PostMapping("/refresh")
  public AccessTokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
    return authService.refresh(request.getRefreshToken());
  }

  /**
   * Revokes a refresh token of the caller.
   *
   * @param jwt the access token of the caller
   * @param request the refresh token to revoke
   */
  @PostMapping("/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logout(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody RefreshRequest request) {
    authService.logout(jwt.getSubject(), request.getRefreshToken());
  }

  /**
   * Starts the forgot password step. It answers the same way for every phone.
   *
   * @param request the phone
   */
  @PostMapping("/forgot-password")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
    authService.forgotPassword(request.getPhone());
  }

  /**
   * Sets a new password with a reset code.
   *
   * @param request the phone, code, and new password
   */
  @PostMapping("/reset-password")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
    authService.resetPassword(request);
  }
}
