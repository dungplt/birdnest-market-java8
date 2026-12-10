package com.birdnest.market.auth.dto;

import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.common.VnMobilePhone;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/** Body of a reset password request. */
public class ResetPasswordRequest {

  private static final String CODE_PATTERN = "[0-9]{" + ValidationLimits.CODE_LENGTH + "}";

  @NotBlank
  @VnMobilePhone
  private String phone;

  @NotBlank
  @Pattern(regexp = CODE_PATTERN)
  private String code;

  @NotBlank
  @Size(min = ValidationLimits.PASSWORD_MIN, max = ValidationLimits.PASSWORD_MAX)
  private String newPassword;

  public String getPhone() {
    return phone;
  }

  public void setPhone(String phone) {
    this.phone = phone;
  }

  public String getCode() {
    return code;
  }

  public void setCode(String code) {
    this.code = code;
  }

  public String getNewPassword() {
    return newPassword;
  }

  public void setNewPassword(String newPassword) {
    this.newPassword = newPassword;
  }
}
