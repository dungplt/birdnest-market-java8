package com.birdnest.market.listing.entity;

import java.time.Instant;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.IdClass;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;

/**
 * One tag of a post, with an optional end. Maps table {@code listing_tag}. The key is the post and
 * the tag, so a tag appears once on a post.
 */
@Entity
@Table(name = "listing_tag")
@IdClass(ListingTagId.class)
public class ListingTag {

  @Id
  @ManyToOne
  @JoinColumn(name = "listing_id")
  private Listing listing;

  @Id
  @ManyToOne
  @JoinColumn(name = "tag_code")
  private Tag tag;

  @Column(name = "ends_at")
  private Instant endsAt;

  /** Creates an empty entity for JPA. */
  public ListingTag() {}

  /**
   * Creates a tag row for a post.
   *
   * @param listing the post
   * @param tag the tag
   * @param endsAt the time when the tag stops to count, or null
   */
  public ListingTag(Listing listing, Tag tag, Instant endsAt) {
    this.listing = listing;
    this.tag = tag;
    this.endsAt = endsAt;
  }

  /**
   * Says if the end of this row has not passed. The switch of the tag is not looked at.
   *
   * @param now the time
   * @return true without an end, or with an end later than now
   */
  public boolean isOpenAt(Instant now) {
    return endsAt == null || endsAt.isAfter(now);
  }

  public Tag getTag() {
    return tag;
  }

  public Instant getEndsAt() {
    return endsAt;
  }

  public void setEndsAt(Instant endsAt) {
    this.endsAt = endsAt;
  }
}
