package com.birdnest.market.order.dto;

import com.birdnest.market.common.ValidationLimits;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/** Body of a ship request: the trip link. It is an http or https link with no spaces. */
public class TripLinkRequest {

  @NotBlank
  @Size(max = ValidationLimits.TRIP_LINK_MAX)
  @Pattern(regexp = "^https?://\\S+$")
  private String tripLink;

  public String getTripLink() {
    return tripLink;
  }

  public void setTripLink(String tripLink) {
    this.tripLink = tripLink;
  }
}
