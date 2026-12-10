package com.birdnest.market.account.dto;

import com.birdnest.market.account.entity.SellerRequest;
import com.birdnest.market.account.entity.SellerRequestStatus;
import java.time.Instant;

/** A seller request in the API format. */
public class SellerRequestResponse {

  private final Long id;
  private final Long userId;
  private final String businessName;
  private final String note;
  private final SellerRequestStatus status;
  private final String rejectReason;
  private final Instant createdAt;
  private final Instant reviewedAt;

  /**
   * Creates the response.
   *
   * @param id the request ID
   * @param userId the ID of the user who submitted the request
   * @param businessName the business name
   * @param note the note
   * @param status the review status
   * @param rejectReason the reason of a rejection, or null
   * @param createdAt the time of submission
   * @param reviewedAt the time of review, or null
   */
  public SellerRequestResponse(Long id, Long userId, String businessName, String note,
      SellerRequestStatus status, String rejectReason, Instant createdAt, Instant reviewedAt) {
    this.id = id;
    this.userId = userId;
    this.businessName = businessName;
    this.note = note;
    this.status = status;
    this.rejectReason = rejectReason;
    this.createdAt = createdAt;
    this.reviewedAt = reviewedAt;
  }

  /**
   * Converts a seller request entity to the response format.
   *
   * @param row the request
   * @return the response
   */
  public static SellerRequestResponse from(SellerRequest row) {
    return new SellerRequestResponse(row.getId(), row.getUserId(), row.getBusinessName(),
        row.getNote(), row.getStatus(), row.getRejectReason(), row.getCreatedAt(),
        row.getReviewedAt());
  }

  public Long getId() {
    return id;
  }

  public Long getUserId() {
    return userId;
  }

  public String getBusinessName() {
    return businessName;
  }

  public String getNote() {
    return note;
  }

  public SellerRequestStatus getStatus() {
    return status;
  }

  public String getRejectReason() {
    return rejectReason;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getReviewedAt() {
    return reviewedAt;
  }
}
