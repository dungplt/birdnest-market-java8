package com.birdnest.market.listing.dto;

import com.birdnest.market.listing.entity.Listing;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** The promotion of a post that counts now. Switched-off special tags stay in it. */
public class PromotionResponse {

  private final long listingId;
  private final int priority;
  private final Instant priorityEndsAt;
  private final List<SpecialTagResponse> specialTags;

  /**
   * Converts a post to its promotion.
   *
   * @param listingId the post ID
   * @param post the post, inside its transaction
   * @param now the time of the request
   */
  public PromotionResponse(long listingId, Listing post, Instant now) {
    this.listingId = listingId;
    this.priority = post.priorityAt(now);
    this.priorityEndsAt = priority == 0 ? null : post.getPriorityEndsAt();
    this.specialTags = post.getTags().stream()
        .filter(row -> row.getTag().isSpecial() && row.isOpenAt(now))
        .map(row -> new SpecialTagResponse(row.getTag().getCode(), row.getEndsAt()))
        .sorted(Comparator.comparing(SpecialTagResponse::getCode))
        .collect(Collectors.toList());
  }

  public long getListingId() {
    return listingId;
  }

  public int getPriority() {
    return priority;
  }

  public Instant getPriorityEndsAt() {
    return priorityEndsAt;
  }

  public List<SpecialTagResponse> getSpecialTags() {
    return specialTags;
  }
}
