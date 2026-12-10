package com.birdnest.market.common;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** A clock that tests can move. It shows real time until a test sets an instant. */
public class MutableClock extends Clock {

  private volatile Instant fixed;

  /**
   * Sets the current instant of the clock.
   *
   * @param instant the new current instant
   */
  public void setInstant(Instant instant) {
    fixed = instant;
  }

  /**
   * Moves the clock forward from its current instant.
   *
   * @param duration the time to add
   */
  public void advance(Duration duration) {
    fixed = instant().plus(duration);
  }

  /** Shows real time again. */
  public void reset() {
    fixed = null;
  }

  @Override
  public ZoneId getZone() {
    return ZoneOffset.UTC;
  }

  @Override
  public Clock withZone(ZoneId zone) {
    // shortcut: the zone stays UTC, the only zone the app uses, upgrade if a test needs another.
    return this;
  }

  @Override
  public Instant instant() {
    Instant now = fixed;
    return now == null ? Instant.now() : now;
  }
}
