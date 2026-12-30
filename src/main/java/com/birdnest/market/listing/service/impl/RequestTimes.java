package com.birdnest.market.listing.service.impl;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.ValidationLimits;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

/** Times of a promotion or tag request. */
final class RequestTimes {

  private static final Duration FARTHEST = Duration.ofDays(ValidationLimits.PROMOTION_DAYS_MAX);

  private RequestTimes() {}

  /**
   * Cuts a time to microseconds, as the database keeps it, so a repeated request is no change. A
   * time too far from now in either direction is an error.
   */
  static Instant checked(OffsetDateTime time, Instant now) {
    if (time == null) {
      return null;
    }
    Instant instant = time.toInstant().truncatedTo(ChronoUnit.MICROS);
    if (instant.isAfter(now.plus(FARTHEST)) || instant.isBefore(now.minus(FARTHEST))) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }
    return instant;
  }
}
