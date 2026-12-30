package com.birdnest.market.listing.dto;

import java.time.Instant;

/** One special tag of a promotion, with its end or null. */
public class SpecialTagResponse {

  private final String code;
  private final Instant endsAt;

  /**
   * Creates the response.
   *
   * @param code the tag code
   * @param endsAt the end, or null
   */
  public SpecialTagResponse(String code, Instant endsAt) {
    this.code = code;
    this.endsAt = endsAt;
  }

  public String getCode() {
    return code;
  }

  public Instant getEndsAt() {
    return endsAt;
  }
}
