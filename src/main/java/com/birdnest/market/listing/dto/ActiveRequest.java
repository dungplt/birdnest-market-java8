package com.birdnest.market.listing.dto;

import javax.validation.constraints.NotNull;

/** Body of a switch: the new state of the post. */
public class ActiveRequest {

  @NotNull
  private Boolean active;

  public Boolean getActive() {
    return active;
  }

  public void setActive(Boolean active) {
    this.active = active;
  }
}
