package com.birdnest.market.account.dto;

import com.birdnest.market.common.ValidationLimits;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/** Body of a seller revoke. The reason is required and is sent to the seller and the buyers. */
public class RevokeSellerRequest {

  @NotBlank
  @Size(max = ValidationLimits.REASON_MAX)
  private String reason;

  public String getReason() {
    return reason;
  }

  public void setReason(String reason) {
    this.reason = reason;
  }
}
