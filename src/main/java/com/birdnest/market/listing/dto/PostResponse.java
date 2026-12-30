package com.birdnest.market.listing.dto;

import com.birdnest.market.listing.entity.Listing;
import com.birdnest.market.listing.entity.ListingLine;
import com.birdnest.market.listing.entity.Tag;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** A post in the API format, with its lines, its seller, and its images. */
public class PostResponse {

  private final long id;
  private final String title;
  private final String description;
  private final boolean active;
  private final List<LineResponse> lines;
  private final List<String> images;
  private final SellerResponse seller;
  private final Instant createdAt;
  private final Instant updatedAt;
  private final List<TagResponse> tags;

  /**
   * Creates the response.
   *
   * @param listing the post
   * @param seller the seller block
   * @param lines the lines, sorted by product type
   * @param tags the tags that count now
   */
  private PostResponse(Listing listing, SellerResponse seller, List<LineResponse> lines,
      List<TagResponse> tags) {
    this.tags = tags;
    this.id = listing.getId();
    this.title = listing.getTitle();
    this.description = listing.getDescription();
    this.active = listing.isActive();
    this.lines = lines;
    // A copy: the lazy list cannot be read after the transaction.
    this.images = new ArrayList<>(listing.getPhotos());
    this.seller = seller;
    this.createdAt = listing.getCreatedAt();
    this.updatedAt = listing.getUpdatedAt();
  }

  /**
   * Converts a post to the response format.
   *
   * @param listing the post, with its lines, inside its transaction
   * @param seller the seller block
   * @param now the time of the request, for the tags that count
   * @param tagOrder the order of the tags
   * @return the response
   */
  public static PostResponse from(Listing listing, SellerResponse seller, Instant now,
      Comparator<Tag> tagOrder) {
    List<LineResponse> lines = listing.getLines().stream()
        .sorted(Comparator.comparing(ListingLine::getProductCode))
        .map(LineResponse::from)
        .collect(Collectors.toList());
    return new PostResponse(listing, seller, lines,
        TagResponse.countingOn(listing, now, tagOrder));
  }

  public long getId() {
    return id;
  }

  public String getTitle() {
    return title;
  }

  public String getDescription() {
    return description;
  }

  public boolean isActive() {
    return active;
  }

  public List<LineResponse> getLines() {
    return lines;
  }

  public List<String> getImages() {
    return images;
  }

  public SellerResponse getSeller() {
    return seller;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public List<TagResponse> getTags() {
    return tags;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
