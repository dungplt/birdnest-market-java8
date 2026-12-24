package com.birdnest.market.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.order.service.OrderExpiryService;
import com.birdnest.market.product.ProductTestSupport;
import com.birdnest.market.product.entity.ProductCode;
import com.birdnest.market.setting.entity.PlatformSetting;
import com.birdnest.market.setting.entity.SettingKey;
import com.birdnest.market.setting.repository.PlatformSettingRepository;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Flow 2 of CR-5 (cancel, reject, expire). Each run places 300 g on a post of 500 g, then one
 * action gives the grams back. A second action on the same order gives ORD-002.
 */
class OrderCancelFlowTest extends PostgresTestBase {

  private static final String POST_GRAMS = "500";
  private static final String ORDER_GRAMS = "300";
  private static final long POST_AFTER_ORDER = 200L;
  private static final long POST_AFTER_GIVE_BACK = 500L;
  private static final int TIMEOUT_DAYS = 2;
  private static final Duration PAST_TIMEOUT = Duration.ofDays(3);
  private static final String ORD_002 = "ORD-002";
  private static final String JSON_CODE = "$.code";
  private static final String CANCEL = "cancel";
  private static final String REJECT = "reject";
  private static final String MAX_GRAMS_TEXT = "1000000";
  private static final long MAX_GRAMS = ValidationLimits.STOCK_GRAMS_MAX;
  private static final String SMALL_ORDER_GRAMS = "50";
  private static final String GRAMS_UNIT = "G";
  private static final String POST_TITLE = "Nest post";
  private static final long RAW_PRICE = 1800000L;

  private final OrderTestSupport support;
  private final OrderExpiryService expiry;
  private final PlatformSettingRepository settings;
  private final MutableClock clock;
  private final ListingTestSupport listings;
  private final ProductTestSupport products;

  @Autowired
  OrderCancelFlowTest(OrderTestSupport support, OrderExpiryService expiry,
      PlatformSettingRepository settings, MutableClock clock, ListingTestSupport listings,
      ProductTestSupport products) {
    this.support = support;
    this.expiry = expiry;
    this.settings = settings;
    this.clock = clock;
    this.listings = listings;
    this.products = products;
  }

  @AfterEach
  void resetClockAndTimeout() {
    clock.reset();
    setTimeoutDays(null);
  }

  @Test
  void buyerCancelGivesGramsBackAndSecondCancelGivesOrd002() throws Exception {
    OrderTestSupport.Post post = support.newPost(POST_GRAMS, null);
    OrderTestSupport.Buyer buyer = support.newBuyer();
    final long orderId = support.placeLine(buyer, post, ORDER_GRAMS);
    assertEquals(POST_AFTER_ORDER, postGrams(post));

    support.cancelOrder(buyer.token(), orderId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(OrderStatus.CANCELLED.name()));
    assertEquals(POST_AFTER_GIVE_BACK, postGrams(post));

    support.cancelOrder(buyer.token(), orderId)
        .andExpect(status().isConflict())
        .andExpect(jsonPath(JSON_CODE).value(ORD_002));
    assertEquals(POST_AFTER_GIVE_BACK, postGrams(post));
  }

  @Test
  void sellerRejectGivesGramsBackAndSecondRejectGivesOrd002() throws Exception {
    OrderTestSupport.Post post = support.newPost(POST_GRAMS, null);
    OrderTestSupport.Buyer buyer = support.newBuyer();
    final long orderId = support.placeLine(buyer, post, ORDER_GRAMS);
    assertEquals(POST_AFTER_ORDER, postGrams(post));

    support.sellerAction(post.sellerToken(), orderId, REJECT)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(OrderStatus.REJECTED.name()));
    assertEquals(POST_AFTER_GIVE_BACK, postGrams(post));

    support.sellerAction(post.sellerToken(), orderId, REJECT)
        .andExpect(status().isConflict())
        .andExpect(jsonPath(JSON_CODE).value(ORD_002));
    assertEquals(POST_AFTER_GIVE_BACK, postGrams(post));
  }

  @Test
  void expiryGivesGramsBackAndSecondCancelGivesOrd002() throws Exception {
    setTimeoutDays(TIMEOUT_DAYS);
    OrderTestSupport.Post post = support.newPost(POST_GRAMS, null);
    OrderTestSupport.Buyer buyer = support.newBuyer();
    clock.setInstant(Instant.now());
    final long orderId = support.placeLine(buyer, post, ORDER_GRAMS);
    assertEquals(POST_AFTER_ORDER, postGrams(post));

    clock.advance(PAST_TIMEOUT);
    assertTrue(expiry.expireOverdue() >= 1);
    // The second action runs on the real clock. The token of the buyer is checked against it.
    clock.reset();

    support.getOrder(buyer.token(), orderId)
        .andExpect(jsonPath("$.status").value(OrderStatus.EXPIRED.name()));
    assertEquals(POST_AFTER_GIVE_BACK, postGrams(post));

    support.cancelOrder(buyer.token(), orderId)
        .andExpect(status().isConflict())
        .andExpect(jsonPath(JSON_CODE).value(ORD_002));
    assertEquals(POST_AFTER_GIVE_BACK, postGrams(post));
  }

  /**
   * The give-back stops at the stock maximum. The post is switched off and filled to the maximum
   * again while the order is open. Then the cancel adds the grams back, and the line stays at the
   * maximum and the cancel succeeds.
   */
  @Test
  void cancelAtStockMaximumGivesBackOnlyUpToTheMaximum() throws Exception {
    String sellerToken = listings.sellerWithLocation();
    listings.setStock(sellerToken, ProductCode.RAW_NEST.name(), MAX_GRAMS_TEXT, GRAMS_UNIT)
        .andExpect(status().isOk());
    long listingId = listings.idOf(listings.create(sellerToken,
        ListingTestSupport.postBody(POST_TITLE, ListingTestSupport.line(
            ProductCode.RAW_NEST.name(), RAW_PRICE, MAX_GRAMS_TEXT, GRAMS_UNIT)))
        .andExpect(status().isCreated()));
    OrderTestSupport.Post post = new OrderTestSupport.Post(sellerToken,
        products.userId(sellerToken), listingId);
    OrderTestSupport.Buyer buyer = support.newBuyer();
    final long orderId = support.placeLine(buyer, post, SMALL_ORDER_GRAMS);
    support.setActive(sellerToken, listingId, false).andExpect(status().isOk());
    listings.update(sellerToken, listingId,
        ListingTestSupport.postBody(POST_TITLE, ListingTestSupport.line(
            ProductCode.RAW_NEST.name(), RAW_PRICE, MAX_GRAMS_TEXT, GRAMS_UNIT)))
        .andExpect(status().isOk());

    support.cancelOrder(buyer.token(), orderId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(OrderStatus.CANCELLED.name()));
    assertEquals(MAX_GRAMS, support.postGrams(listingId, ProductCode.RAW_NEST));
  }

  private long postGrams(OrderTestSupport.Post post) {
    return support.postGrams(post.listingId(), ProductCode.RAW_NEST);
  }

  private void setTimeoutDays(Integer days) {
    PlatformSetting setting =
        settings.findById(SettingKey.ORDER_CONFIRM_TIMEOUT_DAYS.getCode()).orElseThrow(
            IllegalStateException::new);
    setting.setSettingValue(days);
    settings.save(setting);
  }
}
