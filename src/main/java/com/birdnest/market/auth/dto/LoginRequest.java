package com.birdnest.market.auth.dto;

import com.birdnest.market.common.VnMobilePhone;
import javax.validation.constraints.NotBlank;

/** Body of a login request. */
public class LoginRequest {

  @NotBlank
  @VnMobilePhone
  private String phone;

  @NotBlank
  private String password;

  public String getPhone() {
    return phone;
  }

  public void setPhone(String phone) {
    this.phone = phone;
  }

  public String getPassword() {
    return password;
  }

  public void setPassword(String password) {
    this.password = password;
  }
}
