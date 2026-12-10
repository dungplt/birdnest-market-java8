package com.birdnest.market.auth.service;

import com.birdnest.market.auth.dto.AccessTokenResponse;
import com.birdnest.market.auth.dto.LoginRequest;
import com.birdnest.market.auth.dto.ResetPasswordRequest;
import com.birdnest.market.auth.dto.TokenResponse;

/** Login, refresh, logout, and the forgot and reset password steps. */
public interface AuthService {

  /**
   * Checks the phone and password of a user and issues new tokens.
   *
   * @param request the phone and password
   * @return the access and refresh tokens
   */
  TokenResponse login(LoginRequest request);

  /**
   * Issues a new access token. The role is read from the database now.
   *
   * @param refreshToken the refresh token text
   * @return the new access token
   */
  AccessTokenResponse refresh(String refreshToken);

  /**
   * Revokes a refresh token of the caller. A token that is already revoked is accepted.
   *
   * @param callerId the subject of the caller's access token
   * @param refreshToken the refresh token text
   */
  void logout(String callerId, String refreshToken);

  /**
   * Sends a reset code to an unlocked user. It does nothing for other phones, so the caller
   * cannot tell which phones exist.
   *
   * @param phone the phone of the user
   */
  void forgotPassword(String phone);

  /**
   * Sets a new password when the reset code is right. A wrong code counts as an attempt. The
   * attempt is kept even though the request fails.
   *
   * @param request the phone, code, and new password
   */
  void resetPassword(ResetPasswordRequest request);
}
