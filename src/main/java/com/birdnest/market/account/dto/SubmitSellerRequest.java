package com.birdnest.market.account.dto;

import com.birdnest.market.common.ValidationLimits;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/** Body of a seller request. The note may be empty. */
public class SubmitSellerRequest {

  @NotBlank
  @Size(max = ValidationLimits.BUSINESS_NAME_MAX)
  private String businessName;

  @Size(max = ValidationLimits.NOTE_MAX)
  private String note;

  public String getBusinessName() {
    return businessName;
  }

  public void setBusinessName(String businessName) {
    this.businessName = businessName;
  }

  public String getNote() {
    return note;
  }

  public void setNote(String note) {
    this.note = note;
  }
}
