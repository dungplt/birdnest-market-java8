package com.birdnest.market.listing.service.impl;

import static com.birdnest.market.listing.ListingTestSupport.lineOf;
import static com.birdnest.market.listing.ListingTestSupport.postRequest;
import static com.birdnest.market.listing.ListingTestSupport.stockRequest;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.QuantityUnit;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.listing.dto.PostResponse;
import com.birdnest.market.listing.service.SellerListingService;
import com.birdnest.market.order.SellerOrderTestSupport;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.product.ProductTestSupport;
import com.birdnest.market.product.entity.ProductCode;
import com.birdnest.market.product.service.SellerStockService;
import com.birdnest.market.product.service.StockCommitments;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Service tests of {@link StockCommitmentsImpl}. */
class StockCommitmentsImplTest extends PostgresTestBase {

  private static final String RAW_PRICE = "1800000";
  private static final String CLEANED_PRICE = "2600000";
  private static final long RAW_GRAMS = 500L;
  private static final long CLEANED_GRAMS = 200L;
  private static final long ORDER_GRAMS = 300L;
  private static final List<OrderStatus> OPEN_STATUSES = Arrays.asList(OrderStatus.PLACED,
      OrderStatus.SELLER_CONFIRMED, OrderStatus.SHIPPING, OrderStatus.DELIVERED,
      OrderStatus.CUSTOMER_CONFIRMED);
  private static final List<OrderStatus> FINISHED_STATUSES = Arrays.asList(
      OrderStatus.COMPLETED, OrderStatus.CANCELLED, OrderStatus.REJECTED, OrderStatus.EXPIRED);

  private final StockCommitments commitments;
  private final SellerListingService listings;
  private final SellerStockService stocks;
  private final ListingTestSupport support;
  private final ProductTestSupport products;
  private final SellerOrderTestSupport orders;

  @Autowired
  StockCommitmentsImplTest(StockCommitments commitments, SellerListingService listings,
      SellerStockService stocks, ListingTestSupport support, ProductTestSupport products,
      SellerOrderTestSupport orders) {
    this.commitments = commitments;
    this.listings = listings;
    this.stocks = stocks;
    this.support = support;
    this.products = products;
    this.orders = orders;
  }

  @Test
  void sumsSwitchedOnLinesAndOpenOrders() {
    long sellerId = support.directSeller();
    long buyerId = products.saveUser(false);
    stocks.set(sellerId, ProductCode.RAW_NEST.name(), stockRequest("2000", QuantityUnit.G));
    long listingId = listings.create(sellerId,
        postRequest("Open", lineOf("RAW_NEST", RAW_PRICE, "2000", QuantityUnit.G))).getId();
    for (OrderStatus status : OPEN_STATUSES) {
      orders.orderOn(sellerId, buyerId, listingId, status);
    }

    long lineGrams = orders.gramsOf(listingId);
    long heldGrams = OPEN_STATUSES.size() * ORDER_GRAMS;
    assertEquals(lineGrams + heldGrams,
        commitments.committedGrams(sellerId, ProductCode.RAW_NEST));
  }

  @Test
  void ignoresFinishedOrdersAndSwitchedOffPosts() {
    long sellerId = support.directSeller();
    long buyerId = products.saveUser(false);
    stocks.set(sellerId, ProductCode.RAW_NEST.name(), stockRequest("2000", QuantityUnit.G));
    long listingId = listings.create(sellerId,
        postRequest("On", lineOf("RAW_NEST", RAW_PRICE, "500", QuantityUnit.G))).getId();
    PostResponse off = listings.create(sellerId,
        postRequest("Off", lineOf("RAW_NEST", RAW_PRICE, "300", QuantityUnit.G)));
    listings.setActive(sellerId, off.getId(), false);
    for (OrderStatus status : FINISHED_STATUSES) {
      orders.closedOrderOn(sellerId, buyerId, listingId, status);
    }

    assertEquals(RAW_GRAMS, commitments.committedGrams(sellerId, ProductCode.RAW_NEST));
  }

  @Test
  void committedGramsCountOnlySwitchedOnPosts() {
    long sellerId = support.directSeller();
    stocks.set(sellerId, ProductCode.RAW_NEST.name(), stockRequest("2000", QuantityUnit.G));
    stocks.set(sellerId, ProductCode.CLEANED_NEST.name(), stockRequest("2000", QuantityUnit.G));
    listings.create(sellerId, postRequest("On",
        lineOf("RAW_NEST", RAW_PRICE, "500", QuantityUnit.G)));
    PostResponse off = listings.create(sellerId, postRequest("Off",
        lineOf("RAW_NEST", RAW_PRICE, "300", QuantityUnit.G)));
    listings.setActive(sellerId, off.getId(), false);
    listings.create(sellerId, postRequest("Cleaned",
        lineOf("CLEANED_NEST", CLEANED_PRICE, "200", QuantityUnit.G)));

    assertEquals(RAW_GRAMS, commitments.committedGrams(sellerId, ProductCode.RAW_NEST));
    assertEquals(CLEANED_GRAMS, commitments.committedGrams(sellerId, ProductCode.CLEANED_NEST));
  }

  @Test
  void committedGramsOfSellerWithoutPostsIsZero() {
    long sellerId = support.directSeller();

    assertEquals(0L, commitments.committedGrams(sellerId, ProductCode.RAW_NEST));
  }
}
