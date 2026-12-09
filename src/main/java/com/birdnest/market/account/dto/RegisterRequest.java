package com.birdnest.market.account.dto;

import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.common.VnMobilePhone;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/** Body of a registration request. Role, seller, and locked are not read. */
public class RegisterRequest {

  @NotBlank
  @VnMobilePhone
  private String phone;

  @NotBlank
  @Size(min = ValidationLimits.PASSWORD_MIN, max = ValidationLimits.PASSWORD_MAX)
  private String password;

  @NotBlank
  @Size(max = ValidationLimits.NAME_MAX)
  private String fullName;

  @NotBlank
  @Size(max = ValidationLimits.ADDRESS_MAX)
  private String defaultAddress;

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
