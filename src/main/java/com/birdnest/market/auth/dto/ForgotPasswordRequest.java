package com.birdnest.market.auth.dto;

import com.birdnest.market.common.VnMobilePhone;
import javax.validation.constraints.NotBlank;

/** Body of a forgot password request. */
public class ForgotPasswordRequest {

  @NotBlank
  @VnMobilePhone
  private String phone;

  public String getPhone() {
    return phone;
  }

  public void setPhone(String phone) {
    this.phone = phone;
  }
}
