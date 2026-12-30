package com.birdnest.market.listing.entity;

import com.birdnest.market.common.ValidationLimits;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import javax.persistence.CascadeType;
import javax.persistence.CollectionTable;
import javax.persistence.Column;
import javax.persistence.ElementCollection;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.OneToMany;
import javax.persistence.OrderColumn;
import javax.persistence.Table;
import org.hibernate.annotations.BatchSize;

/** A post in a seller's store. Maps table {@code listing}. */
@Entity
@Table(name = "listing")
public class Listing {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "seller_id")
  private Long sellerId;

  @Column(name = "title")
  private String title;

  @Column(name = "description")
  private String description;

  @Column(name = "active")
  private boolean active;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;

  @OneToMany(mappedBy = "listing", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<ListingLine> lines = new ArrayList<>();

  @OneToMany(mappedBy = "listing", cascade = CascadeType.ALL, orphanRemoval = true)
  @BatchSize(size = ValidationLimits.PAGE_SIZE_MAX)
  private List<ListingTag> tags = new ArrayList<>();

  @Column(name = "priority")
  private int priority;

  @Column(name = "priority_ends_at")
  private Instant priorityEndsAt;

  @ElementCollection
  @CollectionTable(name = "listing_photo", joinColumns = @JoinColumn(name = "listing_id"))
  @OrderColumn(name = "position")
  @Column(name = "url")
  @BatchSize(size = ValidationLimits.PAGE_SIZE_MAX)
  private List<String> photos = new ArrayList<>();

  /** Creates an empty entity for JPA and for new posts. */
  public Listing() {}

  public Long getId() {
    return id;
  }

  public Long getSellerId() {
    return sellerId;
  }

  public void setSellerId(Long sellerId) {
    this.sellerId = sellerId;
  }

  public String getTitle() {
    return title;
  }

  public void setTitle(String title) {
    this.title = title;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public boolean isActive() {
    return active;
  }

  public void setActive(boolean active) {
    this.active = active;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
  }

  public List<ListingLine> getLines() {
    return lines;
  }

  public List<ListingTag> getTags() {
    return tags;
  }

  public int getPriority() {
    return priority;
  }

  public void setPriority(int priority) {
    this.priority = priority;
  }

  public Instant getPriorityEndsAt() {
    return priorityEndsAt;
  }

  public void setPriorityEndsAt(Instant priorityEndsAt) {
    this.priorityEndsAt = priorityEndsAt;
  }

  /**
   * Returns the priority that counts at a time: 0 when its end has passed.
   *
   * @param now the time
   * @return the priority
   */
  public int priorityAt(Instant now) {
    return priorityEndsAt == null || priorityEndsAt.isAfter(now) ? priority : 0;
  }

  public List<String> getPhotos() {
    return photos;
  }
}
