package com.birdnest.market.listing.service.impl;

import com.birdnest.market.listing.repository.ListingLineRepository;
import com.birdnest.market.order.repository.OrderLineRepository;
import com.birdnest.market.product.entity.ProductCode;
import com.birdnest.market.product.service.StockCommitments;
import org.springframework.stereotype.Service;

/**
 * Adds up the grams that a seller has committed, by product type: the grams on the switched-on
 * posts, and the grams held by open orders.
 */
@Service
public class StockCommitmentsImpl implements StockCommitments {

  private final ListingLineRepository lines;
  private final OrderLineRepository orderLines;

  /**
   * Creates the service.
   *
   * @param lines data access for post lines
   * @param orderLines data access for order lines
   */
  public StockCommitmentsImpl(ListingLineRepository lines, OrderLineRepository orderLines) {
    this.lines = lines;
    this.orderLines = orderLines;
  }

  /**
   * Returns the grams of one product type on the switched-on posts and on the open orders of a
   * seller.
   *
   * @param sellerId the seller ID
   * @param productCode the product type
   * @return the grams, 0 when there are none
   */
  @Override
  public long committedGrams(Long sellerId, ProductCode productCode) {
    return lines.sumActiveGrams(sellerId, productCode)
        + orderLines.sumOpenGrams(sellerId, productCode);
  }
}
