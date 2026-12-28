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
 * has one product, so {@code lines} has exactly one item. The one field that can be left out is
 * {@code images}: the photo links in order. Without it an edit keeps the photos.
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
