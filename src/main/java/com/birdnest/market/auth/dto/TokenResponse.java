package com.birdnest.market.auth.dto;

/** Body of a successful login. Lifetimes are in seconds. */
public class TokenResponse {

  private final String accessToken;
  private final String refreshToken;
  private final String tokenType;
  private final long accessExpiresIn;
  private final long refreshExpiresIn;

  /**
   * Creates the body.
   *
   * @param accessToken the access token
   * @param refreshToken the refresh token
   * @param tokenType the token type, Bearer
   * @param accessExpiresIn lifetime of the access token in seconds
   * @param refreshExpiresIn lifetime of the refresh token in seconds
   */
  public TokenResponse(String accessToken, String refreshToken, String tokenType,
      long accessExpiresIn, long refreshExpiresIn) {
    this.accessToken = accessToken;
    this.refreshToken = refreshToken;
    this.tokenType = tokenType;
    this.accessExpiresIn = accessExpiresIn;
    this.refreshExpiresIn = refreshExpiresIn;
  }

  public String getAccessToken() {
    return accessToken;
  }

  public String getRefreshToken() {
    return refreshToken;
  }

  public String getTokenType() {
    return tokenType;
  }

  public long getAccessExpiresIn() {
    return accessExpiresIn;
  }

  public long getRefreshExpiresIn() {
    return refreshExpiresIn;
  }
}
