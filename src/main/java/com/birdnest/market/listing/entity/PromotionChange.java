package com.birdnest.market.listing.entity;

import java.time.Instant;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * One change of a tag or of the promotion of a post: who, when, and the values before and after.
 * Maps table {@code promotion_change}. Rows are only added. One of {@code listingId} and {@code
 * tagCode} is set.
 */
@Entity
@Table(name = "promotion_change")
public class PromotionChange {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  private Long id;

  @Column(name = "changed_at")
  private Instant changedAt;

  @Column(name = "admin_id")
  private Long adminId;

  @Column(name = "listing_id")
  private Long listingId;

  @Column(name = "tag_code")
  private String tagCode;

  @Column(name = "before_text")
  private String before;

  @Column(name = "after_text")
  private String after;

  /** Creates an empty entity for JPA, and the probe of a filtered list. */
  public PromotionChange() {}

  private PromotionChange(Instant changedAt, Long adminId, String before, String after) {
    this.changedAt = changedAt;
    this.adminId = adminId;
    this.before = before;
    this.after = after;
  }

  /**
   * Creates the record of a tag change.
   *
   * @param changedAt the time of the change
   * @param adminId the ADMIN who made it
   * @param tagCode the tag
   * @param before the values before, or null for a create
   * @param after the values after
   * @return the record
   */
  public static PromotionChange ofTag(Instant changedAt, Long adminId, String tagCode,
      String before, String after) {
    PromotionChange change = new PromotionChange(changedAt, adminId, before, after);
    change.tagCode = tagCode;
    return change;
  }

  /**
   * Creates the record of a promotion change of a post.
   *
   * @param changedAt the time of the change
   * @param adminId the ADMIN who made it
   * @param listingId the post
   * @param before the values before
   * @param after the values after
   * @return the record
   */
  public static PromotionChange ofPost(Instant changedAt, Long adminId, Long listingId,
      String before, String after) {
    PromotionChange change = new PromotionChange(changedAt, adminId, before, after);
    change.listingId = listingId;
    return change;
  }

  /**
   * Creates a probe for a filtered list. A null value is no condition.
   *
   * @param listingId the post to keep, or null
   * @param tagCode the tag to keep, or null
   * @return the probe
   */
  public static PromotionChange probe(Long listingId, String tagCode) {
    PromotionChange change = new PromotionChange();
    change.listingId = listingId;
    change.tagCode = tagCode;
    return change;
  }

  public Long getId() {
    return id;
  }

  public Instant getChangedAt() {
    return changedAt;
  }

  public Long getAdminId() {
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
