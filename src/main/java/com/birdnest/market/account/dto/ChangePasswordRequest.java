package com.birdnest.market.account.dto;

import com.birdnest.market.common.ValidationLimits;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/** Body of a password change. */
public class ChangePasswordRequest {

  @NotBlank
  private String oldPassword;

  @NotBlank
  @Size(min = ValidationLimits.PASSWORD_MIN, max = ValidationLimits.PASSWORD_MAX)
  private String newPassword;

  public String getOldPassword() {
    return oldPassword;
  }

  public void setOldPassword(String oldPassword) {
    this.oldPassword = oldPassword;
  }

  public String getNewPassword() {
    return newPassword;
  }

  public void setNewPassword(String newPassword) {
    this.newPassword = newPassword;
  }
}
