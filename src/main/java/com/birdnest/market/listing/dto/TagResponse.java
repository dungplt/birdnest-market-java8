package com.birdnest.market.listing.dto;

import com.birdnest.market.listing.entity.Listing;
import com.birdnest.market.listing.entity.ListingTag;
import com.birdnest.market.listing.entity.Tag;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** A tag in the API format. */
public class TagResponse {

  private final String code;
  private final String nameVi;
  private final String nameEn;
  private final boolean special;

  /**
   * Converts a tag to the response format.
   *
   * @param tag the tag
   */
  public TagResponse(Tag tag) {
    this.code = tag.getCode();
    this.nameVi = tag.getNameVi();
    this.nameEn = tag.getNameEn();
    this.special = tag.isSpecial();
  }

  /**
   * Returns the tags of a post that count at a time: the tag is open and the row has not ended.
   *
   * @param post the post, inside its transaction
   * @param now the time
   * @param order the order of the tags
   * @return the tags in this order
   */
  public static List<TagResponse> countingOn(Listing post, Instant now,
      Comparator<Tag> order) {
    return post.getTags().stream()
        .filter(row -> row.getTag().isOpenAt(now) && row.isOpenAt(now))
        .map(ListingTag::getTag)
        .sorted(order)
        .map(TagResponse::new)
        .collect(Collectors.toList());
  }

  public String getCode() {
    return code;
  }

  public String getNameVi() {
    return nameVi;
  }

  public String getNameEn() {
    return nameEn;
  }

  public boolean isSpecial() {
    return special;
  }
}
