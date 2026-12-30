package com.birdnest.market.listing.dto;

import com.birdnest.market.common.ValidationLimits;
import java.util.List;
import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import org.hibernate.validator.constraints.UniqueElements;

/**
 * Body of a post create or edit. An edit replaces the whole post, so all fields are sent. A post
 * has one product, so {@code lines} has exactly one item. Two fields can be left out: {@code
 * images}, the photo links in order, and {@code tags}, the codes of the common tags. Without them
 * an edit keeps the photos or the tags.
 */
public class PostRequest {

  @NotBlank
  @Size(max = ValidationLimits.TITLE_MAX)
  private String title;

  @Size(max = ValidationLimits.DESCRIPTION_MAX)
  private String description;

  @NotNull
  @Size(min = 1, max = ValidationLimits.LISTING_LINES_MAX)
  @Valid
  private List<@NotNull @Valid LineRequest> lines;

  // No rule on the items here: a very long list would then give one error for each item. The
  // service checks each link and stops at the first wrong one.
  @Size(max = ValidationLimits.LISTING_PHOTOS_MAX)
  @UniqueElements
  private List<String> images;

  // No rule on the items here, as for images.
  @Size(max = ValidationLimits.LISTING_TAGS_MAX)
  @UniqueElements
  private List<String> tags;

  // Write-only: a seller cannot send a promotion. Any value, also 0 or [], is refused.
  private Object priority;
  private Object priorityEndsAt;
  private Object specialTags;

  public void setPriority(Object priority) {
    this.priority = priority;
  }

  public void setPriorityEndsAt(Object priorityEndsAt) {
    this.priorityEndsAt = priorityEndsAt;
  }

  public void setSpecialTags(Object specialTags) {
    this.specialTags = specialTags;
  }

  /**
   * Says if the request has a field of a promotion.
   *
   * @return true when one of them is not null
   */
  public boolean hasPromotion() {
    return priority != null || priorityEndsAt != null || specialTags != null;
  }

  public List<String> getTags() {
    return tags;
  }

  public void setTags(List<String> tags) {
    this.tags = tags;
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

  public List<LineRequest> getLines() {
    return lines;
  }

  public void setLines(List<LineRequest> lines) {
    this.lines = lines;
  }

  public List<String> getImages() {
    return images;
  }

  public void setImages(List<String> images) {
    this.images = images;
  }
}
