package com.birdnest.market.listing.entity;

import com.birdnest.market.product.entity.ProductCode;
import java.io.Serializable;
import java.util.Objects;

/** The key of a post line: the post and the product type. */
public class ListingLineId implements Serializable {

  private static final long serialVersionUID = 1L;

  private Long listing;
  private ProductCode productCode;

  /** Creates an empty key for JPA. */
  public ListingLineId() {}

  /**
   * Creates the key.
   *
   * @param listing the post ID
   * @param productCode the product type
   */
  public ListingLineId(Long listing, ProductCode productCode) {
    this.listing = listing;
    this.productCode = productCode;
  }

  @Override
  public boolean equals(Object other) {
    if (!(other instanceof ListingLineId)) {
      return false;
    }
    ListingLineId key = (ListingLineId) other;
    return Objects.equals(listing, key.listing) && productCode == key.productCode;
  }

  @Override
  public int hashCode() {
    return Objects.hash(listing, productCode);
  }
}
