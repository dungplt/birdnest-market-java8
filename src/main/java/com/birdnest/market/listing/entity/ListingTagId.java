package com.birdnest.market.listing.entity;

import java.io.Serializable;
import java.util.Objects;

/** The key of a tag row: the post and the tag code. */
public class ListingTagId implements Serializable {

  private static final long serialVersionUID = 1L;

  private Long listing;
  private String tag;

  @Override
  public boolean equals(Object other) {
    if (!(other instanceof ListingTagId)) {
      return false;
    }
    ListingTagId key = (ListingTagId) other;
    return Objects.equals(listing, key.listing) && Objects.equals(tag, key.tag);
  }

  @Override
  public int hashCode() {
    return Objects.hash(listing, tag);
  }
}
