package com.birdnest.market.listing.service.impl;

import com.birdnest.market.listing.repository.ListingLineRepository;
import com.birdnest.market.product.entity.ProductCode;
import com.birdnest.market.product.service.StockCommitments;
import org.springframework.stereotype.Service;

/** Adds up the grams on the switched-on posts of a seller, by product type. */
@Service
public class StockCommitmentsImpl implements StockCommitments {

  private final ListingLineRepository lines;

  /**
   * Creates the service.
   *
   * @param lines data access for post lines
   */
  public StockCommitmentsImpl(ListingLineRepository lines) {
    this.lines = lines;
  }

  /**
   * Returns the grams of one product type on the switched-on posts of a seller.
   *
   * @param sellerId the seller ID
   * @param productCode the product type
   * @return the grams, 0 when there are none
   */
  @Override
  public long committedGrams(Long sellerId, ProductCode productCode) {
    return lines.sumActiveGrams(sellerId, productCode);
  }
}
