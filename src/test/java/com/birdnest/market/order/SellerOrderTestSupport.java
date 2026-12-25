package com.birdnest.market.order;

import static com.birdnest.market.listing.ListingTestSupport.lineOf;
import static com.birdnest.market.listing.ListingTestSupport.postRequest;
import static com.birdnest.market.listing.ListingTestSupport.stockRequest;

import com.birdnest.market.common.QuantityUnit;
import com.birdnest.market.listing.entity.ListingLine;
import com.birdnest.market.listing.entity.ListingLineId;
import com.birdnest.market.listing.repository.ListingLineRepository;
import com.birdnest.market.listing.service.SellerListingService;
import com.birdnest.market.order.entity.CustomerOrder;
import com.birdnest.market.order.entity.OrderLine;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.order.repository.OrderRepository;
import com.birdnest.market.product.entity.ProductCode;
import com.birdnest.market.product.service.SellerStockService;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * Creates orders for seller tests. An order is saved with its lines, and the post line is cut by
 * the ordered grams, as the place of an order does.
 */
@Component
public class SellerOrderTestSupport {

  private static final String RAW = "RAW_NEST";
  private static final String RAW_PRICE = "1800000";
  private static final long RAW_PRICE_VALUE = 1800000L;
  private static final long ORDER_GRAMS = 300L;
  private static final long ORDER_TOTAL = 5400000L;
  private static final String TITLE = "Raw nest";
  private static final String ADDRESS = "1 Test Street";
  private static final String PHONE = "+84901234567";

  private final SellerListingService listings;
  private final SellerStockService stocks;
  private final OrderRepository orders;
  private final ListingLineRepository lines;

  /**
   * Creates the helper.
   *
   * @param listings the post logic, to create posts
   * @param stocks the stock logic, to set the stock of a seller
   * @param orders data access for orders
   * @param lines data access for post lines
   */
  public SellerOrderTestSupport(SellerListingService listings, SellerStockService stocks,
      OrderRepository orders, ListingLineRepository lines) {
    this.listings = listings;
    this.stocks = stocks;
    this.orders = orders;
    this.lines = lines;
  }

  /**
   * Creates a post of a seller with 500 g of raw nest, and 1,000 g of raw nest in stock.
   *
   * @param sellerId the seller ID, a seller with a location
   * @return the post ID
   */
  public long postOf(long sellerId) {
    stocks.set(sellerId, RAW, stockRequest("1000", QuantityUnit.G));
    return listings.create(sellerId,
        postRequest(TITLE, lineOf(RAW, RAW_PRICE, "500", QuantityUnit.G))).getId();
  }

  /**
   * Saves an order of 300 g of raw nest on a post, with the given status. The post line is cut
   * by 300 g.
   *
   * @param sellerId the seller ID
   * @param buyerId the buyer ID
   * @param listingId the post ID
   * @param status the status of the new order
   * @return the order ID
   */
  public long orderOn(long sellerId, long buyerId, long listingId, OrderStatus status) {
    ListingLine line = lines.findById(new ListingLineId(listingId, ProductCode.RAW_NEST))
        .orElseThrow(IllegalStateException::new);
    line.setGrams(line.getGrams() - ORDER_GRAMS);
    lines.save(line);
    return saveOrder(sellerId, buyerId, listingId, status);
  }

  /**
   * Saves an order of 300 g of raw nest on a post, with the given status, and does not cut the
   * post line. Use it for a finished order (COMPLETED, CANCELLED, REJECTED, or EXPIRED), which
   * holds no grams.
   *
   * @param sellerId the seller ID
   * @param buyerId the buyer ID
   * @param listingId the post ID
   * @param status the status of the new order
   * @return the order ID
   */
  public long closedOrderOn(long sellerId, long buyerId, long listingId, OrderStatus status) {
    return saveOrder(sellerId, buyerId, listingId, status);
  }

  private long saveOrder(long sellerId, long buyerId, long listingId, OrderStatus status) {
    Instant now = Instant.now();
    CustomerOrder order = new CustomerOrder();
    order.setBuyerId(buyerId);
    order.setSellerId(sellerId);
    order.setStatus(status);
    order.setTotalAmount(ORDER_TOTAL);
    order.setDeliveryAddress(ADDRESS);
    order.setPhone(PHONE);
    order.setCreatedAt(now);
    order.setUpdatedAt(now);
    OrderLine orderLine = new OrderLine(listingId, TITLE, ProductCode.RAW_NEST, RAW_PRICE_VALUE,
        ORDER_GRAMS, false, true, ORDER_TOTAL);
    orderLine.setCustomerOrder(order);
    order.getLines().add(orderLine);
    return orders.save(order).getId();
  }

  /**
   * Returns the status of an order.
   *
   * @param orderId the order ID
   * @return the status
   */
  public OrderStatus statusOf(long orderId) {
    return orders.findById(orderId).orElseThrow(IllegalStateException::new).getStatus();
  }

  /**
   * Returns the grams of raw nest on a post line.
   *
   * @param listingId the post ID
   * @return the grams
   */
  public long gramsOf(long listingId) {
    return lines.findById(new ListingLineId(listingId, ProductCode.RAW_NEST))
        .orElseThrow(IllegalStateException::new).getGrams();
  }
}
