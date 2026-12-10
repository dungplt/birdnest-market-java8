package com.birdnest.market.account.dto;

import com.birdnest.market.common.ValidationLimits;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/** Body of a seller request rejection. The reason is required. */
public class RejectSellerRequest {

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
