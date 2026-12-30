package com.birdnest.market.listing.dto;

import com.birdnest.market.listing.entity.Tag;
import java.time.Instant;

/** A tag in the admin format: also shows the switch and the period. */
public class AdminTagResponse extends TagResponse {

  private final boolean active;
  private final Instant startsAt;
  private final Instant endsAt;

  /**
   * Converts a tag to the admin format.
   *
   * @param tag the tag
   */
  public AdminTagResponse(Tag tag) {
    super(tag);
    this.active = tag.isActive();
    this.startsAt = tag.getStartsAt();
    this.endsAt = tag.getEndsAt();
  }

  public boolean isActive() {
    return active;
  }

  public Instant getStartsAt() {
    return startsAt;
  }

  public Instant getEndsAt() {
    return endsAt;
  }
}
