package com.birdnest.market.listing.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;
import java.time.OffsetDateTime;

/** One special tag of a promotion change, with an optional end. */
public class SpecialTagRequest {

  private String code;
  // Strict: an empty text is an error. If not, it would mean "no end".
  @JsonFormat(lenient = OptBoolean.FALSE)
  private OffsetDateTime endsAt;

  public String getCode() {
    return code;
  }

  public void setCode(String code) {
    this.code = code;
  }

  public OffsetDateTime getEndsAt() {
    return endsAt;
  }

  public void setEndsAt(OffsetDateTime endsAt) {
    this.endsAt = endsAt;
  }
}
