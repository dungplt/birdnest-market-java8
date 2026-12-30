package com.birdnest.market.listing.dto;

import com.birdnest.market.common.ValidationLimits;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import javax.validation.constraints.Digits;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/** Body of a promotion change. It replaces the priority, its end, and all special tags. */
public class PromotionRequest {

  private static final int PRIORITY_DIGITS = 3;

  // A decimal type: an integer type would cut 1.5 to 1 with no error.
  @NotNull
  @Min(0)
  @Max(ValidationLimits.PRIORITY_MAX)
  @Digits(integer = PRIORITY_DIGITS, fraction = 0)
  private BigDecimal priority;

  // Strict: an empty text is an error. If not, it would mean "no end".
  @JsonFormat(lenient = OptBoolean.FALSE)
  private OffsetDateTime priorityEndsAt;

  // No rule on the items here: the service checks them and stops at the first wrong one.
  @NotNull
  @Size(max = ValidationLimits.SPECIAL_TAGS_MAX)
  private List<SpecialTagRequest> specialTags;

  public BigDecimal getPriority() {
    return priority;
  }

  public void setPriority(BigDecimal priority) {
    this.priority = priority;
  }

  public OffsetDateTime getPriorityEndsAt() {
    return priorityEndsAt;
  }

  public void setPriorityEndsAt(OffsetDateTime priorityEndsAt) {
    this.priorityEndsAt = priorityEndsAt;
  }

  public List<SpecialTagRequest> getSpecialTags() {
    return specialTags;
  }

  public void setSpecialTags(List<SpecialTagRequest> specialTags) {
    this.specialTags = specialTags;
  }
}
