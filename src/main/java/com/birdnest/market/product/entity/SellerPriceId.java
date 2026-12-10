package com.birdnest.market.product.entity;

import java.io.Serializable;
import java.util.Objects;

/** The key of a seller price row: the seller and the product. */
public class SellerPriceId implements Serializable {

  private static final long serialVersionUID = 1L;

  private Long sellerId;
  private ProductCode productCode;

  /** Creates an empty key for JPA. */
  public SellerPriceId() {}

  /**
   * Creates the key.
   *
   * @param sellerId the seller ID
   * @param productCode the product code
   */
  public SellerPriceId(Long sellerId, ProductCode productCode) {
    this.sellerId = sellerId;
    this.productCode = productCode;
  }

  @Override
  public boolean equals(Object other) {
    if (!(other instanceof SellerPriceId)) {
      return false;
    }
    SellerPriceId key = (SellerPriceId) other;
    return Objects.equals(sellerId, key.sellerId) && productCode == key.productCode;
  }

  @Override
  public int hashCode() {
    return Objects.hash(sellerId, productCode);
  }
}
