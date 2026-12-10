package com.birdnest.market.auth.dto;

import javax.validation.constraints.NotBlank;

/** Body of a refresh or logout request. */
public class RefreshRequest {

  @NotBlank
  private String refreshToken;

  public String getRefreshToken() {
    return refreshToken;
  }

  public void setRefreshToken(String refreshToken) {
    this.refreshToken = refreshToken;
  }
}
