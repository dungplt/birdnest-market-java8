package com.birdnest.market.product.service;

import com.birdnest.market.product.entity.ProductCode;

/**
 * Grams that a seller has on switched-on posts. The listing feature implements it, so that the
 * product feature does not depend on the listing feature.
 */
public interface StockCommitments {

  /**
   * Returns the grams of one product type on the switched-on posts of a seller.
   *
   * @param sellerId the seller ID
   * @param productCode the product type
   * @return the grams, 0 when the seller has no such post
   */
  long committedGrams(Long sellerId, ProductCode productCode);
}
