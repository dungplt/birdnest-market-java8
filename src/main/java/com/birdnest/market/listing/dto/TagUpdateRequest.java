package com.birdnest.market.listing.dto;

import static com.birdnest.market.listing.dto.TagRequest.NO_CONTROL_CHARACTERS;

import com.birdnest.market.common.ValidationLimits;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;
import java.time.OffsetDateTime;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/** Body of a tag update. The code and the special mark never change. */
public class TagUpdateRequest {

  @NotBlank
  @Size(max = ValidationLimits.TAG_NAME_MAX)
  @Pattern(regexp = NO_CONTROL_CHARACTERS)
  private String nameVi;

  @NotBlank
  @Size(max = ValidationLimits.TAG_NAME_MAX)
  @Pattern(regexp = NO_CONTROL_CHARACTERS)
  private String nameEn;

  @NotNull
  private Boolean active;

  // Strict: an empty text is an error. If not, it would mean "no limit".
  @JsonFormat(lenient = OptBoolean.FALSE)
  private OffsetDateTime startsAt;

  @JsonFormat(lenient = OptBoolean.FALSE)
  private OffsetDateTime endsAt;

  public String getNameVi() {
    return nameVi;
  }

  public void setNameVi(String nameVi) {
    this.nameVi = nameVi;
  }

  public String getNameEn() {
    return nameEn;
  }

  public void setNameEn(String nameEn) {
    this.nameEn = nameEn;
  }

  public Boolean getActive() {
    return active;
  }

  public void setActive(Boolean active) {
    this.active = active;
  }

  public OffsetDateTime getStartsAt() {
    return startsAt;
  }

  public void setStartsAt(OffsetDateTime startsAt) {
    this.startsAt = startsAt;
  }

  public OffsetDateTime getEndsAt() {
    return endsAt;
  }

  public void setEndsAt(OffsetDateTime endsAt) {
    this.endsAt = endsAt;
  }
}
