package com.birdnest.market.auth.dto;

/** Body of a successful refresh. The lifetime is in seconds. */
public class AccessTokenResponse {

  private final String accessToken;
  private final String tokenType;
  private final long accessExpiresIn;

  /**
   * Creates the body.
   *
   * @param accessToken the new access token
   * @param tokenType the token type, Bearer
   * @param accessExpiresIn lifetime of the access token in seconds
   */
  public AccessTokenResponse(String accessToken, String tokenType, long accessExpiresIn) {
    this.accessToken = accessToken;
    this.tokenType = tokenType;
    this.accessExpiresIn = accessExpiresIn;
  }

  public String getAccessToken() {
    return accessToken;
  }

  public String getTokenType() {
    return tokenType;
  }

  public long getAccessExpiresIn() {
    return accessExpiresIn;
  }
}
