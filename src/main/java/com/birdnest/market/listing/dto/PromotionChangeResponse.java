package com.birdnest.market.listing.dto;

import com.birdnest.market.listing.entity.PromotionChange;
import java.time.Instant;

/** One record of a tag or promotion change, in the API format. */
public class PromotionChangeResponse {

  private final long id;
  private final Instant changedAt;
  private final long adminId;
  private final Long listingId;
  private final String tagCode;
  private final String before;
  private final String after;

  /**
   * Converts a record to the response format.
   *
   * @param change the record
   */
  public PromotionChangeResponse(PromotionChange change) {
    this.id = change.getId();
    this.changedAt = change.getChangedAt();
    this.adminId = change.getAdminId();
    this.listingId = change.getListingId();
    this.tagCode = change.getTagCode();
    this.before = change.getBefore();
    this.after = change.getAfter();
  }

  public long getId() {
    return id;
  }

  public Instant getChangedAt() {
    return changedAt;
  }

  public long getAdminId() {
    return adminId;
  }

  public Long getListingId() {
    return listingId;
  }

  public String getTagCode() {
    return tagCode;
  }

  public String getBefore() {
    return before;
  }

  public String getAfter() {
    return after;
  }
}
