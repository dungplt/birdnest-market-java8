package com.birdnest.market.order.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.order.SellerOrderTestSupport;
import com.birdnest.market.order.dto.OrderResponse;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.order.service.SellerOrderService;
import com.birdnest.market.product.ProductTestSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;

/** Service tests of {@link SellerOrderServiceImpl}: each allowed and each refused status change. */
class SellerOrderServiceImplTest extends PostgresTestBase {

  private static final String TRIP_LINK = "https://maps.example.com/trip/1";
  private static final long RAW_GRAMS_AFTER_ORDER = 200L;
  private static final long RAW_GRAMS_FULL = 500L;

  private final SellerOrderService service;
  private final SellerOrderTestSupport support;
  private final ListingTestSupport listings;
  private final ProductTestSupport products;

  @Autowired
  SellerOrderServiceImplTest(SellerOrderService service, SellerOrderTestSupport support,
      ListingTestSupport listings, ProductTestSupport products) {
    this.service = service;
    this.support = support;
    this.listings = listings;
    this.products = products;
  }

  @Test
  void confirmPlacedOrderSetsSellerConfirmed() {
    long sellerId = listings.directSeller();
    long listingId = support.postOf(sellerId);
    long orderId = support.orderOn(sellerId, products.saveUser(false), listingId,
        OrderStatus.PLACED);

    OrderResponse order = service.confirm(sellerId, orderId);

    assertEquals("SELLER_CONFIRMED", order.getStatus());
    assertEquals(OrderStatus.SELLER_CONFIRMED, support.statusOf(orderId));
  }

  @Test
  void rejectPlacedOrderSetsRejectedAndGivesGramsBack() {
    long sellerId = listings.directSeller();
    long listingId = support.postOf(sellerId);
    long orderId = support.orderOn(sellerId, products.saveUser(false), listingId,
        OrderStatus.PLACED);
    assertEquals(RAW_GRAMS_AFTER_ORDER, support.gramsOf(listingId));

    OrderResponse order = service.reject(sellerId, orderId);

    assertEquals("REJECTED", order.getStatus());
    assertEquals(RAW_GRAMS_FULL, support.gramsOf(listingId));
  }

  @Test
  void shipSellerConfirmedOrderSetsShippingAndTripLink() {
    long sellerId = listings.directSeller();
    long listingId = support.postOf(sellerId);
    long orderId = support.orderOn(sellerId, products.saveUser(false), listingId,
        OrderStatus.SELLER_CONFIRMED);

    OrderResponse order = service.ship(sellerId, orderId, TRIP_LINK);

    assertEquals("SHIPPING", order.getStatus());
    assertEquals(TRIP_LINK, order.getTripLink());
  }

  @Test
  void deliverShippingOrderSetsDelivered() {
    long sellerId = listings.directSeller();
    long listingId = support.postOf(sellerId);
    long orderId = support.orderOn(sellerId, products.saveUser(false), listingId,
        OrderStatus.SHIPPING);

    OrderResponse order = service.deliver(sellerId, orderId);

    assertEquals("DELIVERED", order.getStatus());
    assertEquals(OrderStatus.DELIVERED, support.statusOf(orderId));
  }

  @ParameterizedTest(name = "{0} from {1} is refused")
  @MethodSource("refusedChanges")
  void refusedChangeGivesOrderStatusInvalidAndKeepsStatus(Action action, OrderStatus from) {
    long sellerId = listings.directSeller();
    long listingId = support.postOf(sellerId);
    long orderId = support.orderOn(sellerId, products.saveUser(false), listingId, from);

    BusinessException ex = assertThrows(BusinessException.class,
        () -> action.run(service, sellerId, orderId));

    assertEquals(ErrorCode.ORDER_STATUS_INVALID, ex.getErrorCode());
    assertEquals(from, support.statusOf(orderId));
  }

  /** The four status changes of a seller. Each one is allowed from one status only. */
  private enum Action {
    CONFIRM(OrderStatus.PLACED),
    REJECT(OrderStatus.PLACED),
    SHIP(OrderStatus.SELLER_CONFIRMED),
    DELIVER(OrderStatus.SHIPPING);

    private final OrderStatus allowedFrom;

    Action(OrderStatus allowedFrom) {
      this.allowedFrom = allowedFrom;
    }

    void run(SellerOrderService service, long sellerId, long orderId) {
      switch (this) {
        case CONFIRM:
          service.confirm(sellerId, orderId);
          break;
        case REJECT:
          service.reject(sellerId, orderId);
          break;
        case SHIP:
          service.ship(sellerId, orderId, TRIP_LINK);
          break;
        default:
          service.deliver(sellerId, orderId);
          break;
      }
    }
  }

  /** Every pair of an action and a status other than the allowed one. */
  static Stream<Arguments> refusedChanges() {
    List<Arguments> rows = new ArrayList<>();
    for (Action action : Action.values()) {
      for (OrderStatus from : OrderStatus.values()) {
        if (from != action.allowedFrom) {
          rows.add(Arguments.of(action, from));
        }
      }
    }
    return rows.stream();
  }
}
