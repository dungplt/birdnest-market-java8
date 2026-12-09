package com.birdnest.market.account.dto;

import com.birdnest.market.common.ValidationLimits;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/** Body of a profile update. */
public class UpdateProfileRequest {

  @NotBlank
  @Size(max = ValidationLimits.NAME_MAX)
  private String fullName;

  @NotBlank
  @Size(max = ValidationLimits.ADDRESS_MAX)
  private String defaultAddress;

  public String getFullName() {
    return fullName;
  }

  public void setFullName(String fullName) {
    this.fullName = fullName;
  }

  public String getDefaultAddress() {
    return defaultAddress;
  }

  public void setDefaultAddress(String defaultAddress) {
    this.defaultAddress = defaultAddress;
  }
}
