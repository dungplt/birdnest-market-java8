package com.birdnest.market.order.dto;

import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.common.VnMobilePhone;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/**
 * Body of a checkout. All fields are optional. Without an address and a phone, the profile of the
 * buyer is used. The payment method is COD when it is left out.
 */
public class CheckoutRequest {

  @Size(max = ValidationLimits.ADDRESS_MAX)
  private String deliveryAddress;

  @VnMobilePhone
  private String phone;

  @Pattern(regexp = "^(COD|ONLINE)$")
  private String paymentMethod;

  public String getDeliveryAddress() {
    return deliveryAddress;
  }

  public void setDeliveryAddress(String deliveryAddress) {
    this.deliveryAddress = deliveryAddress;
  }

  public String getPhone() {
    return phone;
  }

  public void setPhone(String phone) {
    this.phone = phone;
  }

  public String getPaymentMethod() {
    return paymentMethod;
  }

  public void setPaymentMethod(String paymentMethod) {
    this.paymentMethod = paymentMethod;
  }
}
