package com.birdnest.market.listing.dto;

import com.birdnest.market.common.ValidationLimits;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;
import java.time.OffsetDateTime;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/** Body of a tag create. */
public class TagRequest {

  static final String NO_CONTROL_CHARACTERS = "\\P{Cc}*";

  // A capital letter first, then capital letters, digits, and _.
  @NotNull
  @Size(max = ValidationLimits.TAG_CODE_MAX)
  @Pattern(regexp = "[A-Z][A-Z0-9_]*")
  private String code;

  @NotBlank
  @Size(max = ValidationLimits.TAG_NAME_MAX)
  @Pattern(regexp = NO_CONTROL_CHARACTERS)
  private String nameVi;

  @NotBlank
  @Size(max = ValidationLimits.TAG_NAME_MAX)
  @Pattern(regexp = NO_CONTROL_CHARACTERS)
  private String nameEn;

  @NotNull
  private Boolean special;

  // Strict: an empty text is an error. If not, it would mean "no limit".
  @JsonFormat(lenient = OptBoolean.FALSE)
  private OffsetDateTime startsAt;

  @JsonFormat(lenient = OptBoolean.FALSE)
  private OffsetDateTime endsAt;

  public String getCode() {
    return code;
  }

  public void setCode(String code) {
    this.code = code;
  }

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

  public Boolean getSpecial() {
    return special;
  }

  public void setSpecial(Boolean special) {
    this.special = special;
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
