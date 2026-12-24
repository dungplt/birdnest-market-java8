package com.birdnest.market.order.entity;

import com.birdnest.market.product.entity.ProductCode;
import java.io.Serializable;
import java.util.Objects;

/** The key of a cart item: the buyer, the post, and the product type. */
public class CartItemId implements Serializable {

  private static final long serialVersionUID = 1L;

  private Long buyerId;
  private Long listingId;
  private ProductCode productCode;

  /** Creates an empty key for JPA. */
  public CartItemId() {}

  /**
   * Creates the key.
   *
   * @param buyerId the buyer ID
   * @param listingId the post ID
   * @param productCode the product type
   */
  public CartItemId(Long buyerId, Long listingId, ProductCode productCode) {
    this.buyerId = buyerId;
    this.listingId = listingId;
    this.productCode = productCode;
  }

  @Override
  public boolean equals(Object other) {
    if (!(other instanceof CartItemId)) {
      return false;
    }
    CartItemId key = (CartItemId) other;
    return Objects.equals(buyerId, key.buyerId) && Objects.equals(listingId, key.listingId)
        && productCode == key.productCode;
  }

  @Override
  public int hashCode() {
    return Objects.hash(buyerId, listingId, productCode);
  }
}
