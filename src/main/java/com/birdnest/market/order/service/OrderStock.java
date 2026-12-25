package com.birdnest.market.order.service;

import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.listing.entity.ListingLine;
import com.birdnest.market.listing.entity.ListingLineId;
import com.birdnest.market.listing.repository.ListingLineRepository;
import com.birdnest.market.order.entity.CustomerOrder;
import com.birdnest.market.order.entity.OrderLine;
import com.birdnest.market.product.repository.SellerStockRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Moves the grams of an order between the post lines and the seller stock. The caller holds the
 * seller lock and the order lock (see {@link OrderLocks}).
 */
@Component
public class OrderStock {

  private final ListingLineRepository listingLines;
  private final SellerStockRepository sellerStocks;
  private final Clock clock;

  /**
   * Creates the helper.
   *
   * @param listingLines data access for post lines
   * @param sellerStocks data access for seller stock
   * @param clock the clock for all times
   */
  public OrderStock(ListingLineRepository listingLines, SellerStockRepository sellerStocks,
      Clock clock) {
    this.listingLines = listingLines;
    this.sellerStocks = sellerStocks;
    this.clock = clock;
  }

  /**
   * Gives the held grams back to the post line of each order line. A line that the seller
   * removed is skipped, and its grams are not restored. The grams of a line stop at
   * {@link ValidationLimits#STOCK_GRAMS_MAX}, so the update is not refused by the database. Used
   * for cancel, reject, expiry, and revoke.
   *
   * @param order the order, with its lines
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void giveBack(CustomerOrder order) {
    for (OrderLine line : order.getLines()) {
      ListingLineId key = new ListingLineId(line.getListingId(), line.getProductCode());
      Optional<ListingLine> postLine = listingLines.findById(key);
      if (postLine.isPresent()) {
        ListingLine post = postLine.get();
        post.setGrams(Math.min(post.getGrams() + line.getGrams(),
            ValidationLimits.STOCK_GRAMS_MAX));
      }
    }
  }

  /**
   * Lowers the seller stock by the ordered grams. Used when the order is completed. The stock row
   * must exist and must hold enough grams: the stock rule of the open orders keeps that true.
   *
   * @param order the order, with its lines
   * @throws IllegalStateException when a stock row is missing or holds fewer grams than ordered
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void complete(CustomerOrder order) {
    Instant now = Instant.now(clock);
    for (OrderLine line : order.getLines()) {
      int rows = sellerStocks.decrease(order.getSellerId(), line.getProductCode().name(),
          line.getGrams(), now);
      if (rows == 0) {
        throw new IllegalStateException("Seller stock is missing or below the ordered grams.");
      }
    }
  }
}
