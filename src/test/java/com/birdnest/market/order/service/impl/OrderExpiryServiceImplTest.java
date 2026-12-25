package com.birdnest.market.order.service.impl;

import static com.birdnest.market.listing.ListingTestSupport.lineOf;
import static com.birdnest.market.listing.ListingTestSupport.postRequest;
import static com.birdnest.market.listing.ListingTestSupport.stockRequest;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.QuantityUnit;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.listing.entity.ListingLineId;
import com.birdnest.market.listing.repository.ListingLineRepository;
import com.birdnest.market.listing.service.SellerListingService;
import com.birdnest.market.order.entity.CustomerOrder;
import com.birdnest.market.order.entity.OrderLine;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.order.repository.OrderRepository;
import com.birdnest.market.order.service.OrderExpiryService;
import com.birdnest.market.product.ProductTestSupport;
import com.birdnest.market.product.entity.ProductCode;
import com.birdnest.market.product.service.SellerStockService;
import com.birdnest.market.setting.entity.PlatformSetting;
import com.birdnest.market.setting.entity.SettingKey;
import com.birdnest.market.setting.repository.PlatformSettingRepository;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Service tests of {@link OrderExpiryServiceImpl}, on the test database and the test clock. */
class OrderExpiryServiceImplTest extends PostgresTestBase {

  private static final Instant NOW = Instant.parse("2026-12-15T03:00:00Z");
  private static final int TIMEOUT_DAYS = 2;
  private static final Duration OLDER = Duration.ofDays(3);
  private static final Duration NEWER = Duration.ofDays(1);
  private static final String RAW_PRICE = "1800000";
  private static final long PRICE = 1800000L;
  private static final long POST_GRAMS = 500L;
  private static final long LEFT_ON_POST = 200L;
  private static final long ORDERED_GRAMS = 300L;
  private static final long LINE_TOTAL = 5400000L;
  private static final String PHONE = "+84901234567";
  private static final String ADDRESS = "12 Le Loi, Ho Chi Minh";

  private final OrderExpiryService expiry;
  private final OrderRepository orders;
  private final ListingLineRepository listingLines;
  private final PlatformSettingRepository settings;
  private final AppUserRepository users;
  private final SellerListingService listings;
  private final SellerStockService stocks;
  private final ListingTestSupport listingSupport;
  private final ProductTestSupport products;
  private final MutableClock clock;

  @Autowired
  OrderExpiryServiceImplTest(OrderExpiryService expiry, OrderRepository orders,
      ListingLineRepository listingLines, PlatformSettingRepository settings,
      AppUserRepository users, SellerListingService listings, SellerStockService stocks,
      ListingTestSupport listingSupport, ProductTestSupport products, MutableClock clock) {
    this.expiry = expiry;
    this.orders = orders;
    this.listingLines = listingLines;
    this.settings = settings;
    this.users = users;
    this.listings = listings;
    this.stocks = stocks;
    this.listingSupport = listingSupport;
    this.products = products;
    this.clock = clock;
  }

  @BeforeEach
  void setClock() {
    clock.setInstant(NOW);
  }

  @AfterEach
  void resetTimeout() {
    setTimeoutDays(null);
  }

  @Test
  void expiresOnlyPlacedOrdersOlderThanTimeout() {
    setTimeoutDays(TIMEOUT_DAYS);
    long sellerId = listingSupport.directSeller();
    long buyerId = products.saveUser(false);
    long listingId = newPost(sellerId, LEFT_ON_POST);
    long overdue = newOrder(sellerId, buyerId, listingId, OrderStatus.PLACED, NOW.minus(OLDER));
    final long recent =
        newOrder(sellerId, buyerId, listingId, OrderStatus.PLACED, NOW.minus(NEWER));
    final long confirmed =
        newOrder(sellerId, buyerId, listingId, OrderStatus.SELLER_CONFIRMED, NOW.minus(OLDER));

    // Other tests share the database, so other overdue orders may also expire.
    assertTrue(expiry.expireOverdue() >= 1);

    assertEquals(OrderStatus.EXPIRED, statusOf(overdue));
    assertEquals(NOW, orders.findById(overdue).get().getUpdatedAt());
    assertEquals(OrderStatus.PLACED, statusOf(recent));
    assertEquals(OrderStatus.SELLER_CONFIRMED, statusOf(confirmed));
  }

  @Test
  void doesNothingWhenSettingHasNoValue() {
    setTimeoutDays(null);
    long sellerId = listingSupport.directSeller();
    long buyerId = products.saveUser(false);
    long listingId = newPost(sellerId, LEFT_ON_POST);
    long order = newOrder(sellerId, buyerId, listingId, OrderStatus.PLACED, NOW.minus(OLDER));

    assertEquals(0, expiry.expireOverdue());

    assertEquals(OrderStatus.PLACED, statusOf(order));
    assertEquals(LEFT_ON_POST, gramsOnPost(listingId));
  }

  @Test
  void givesGramsBackOnExpiry() {
    setTimeoutDays(TIMEOUT_DAYS);
    long sellerId = listingSupport.directSeller();
    long buyerId = products.saveUser(false);
    long listingId = newPost(sellerId, LEFT_ON_POST);
    long order = newOrder(sellerId, buyerId, listingId, OrderStatus.PLACED, NOW.minus(OLDER));
    // The seller flag is off, as after a revoke. The expiry must still work.
    revokeSeller(sellerId);

    expiry.expireOverdue();

    assertEquals(OrderStatus.EXPIRED, statusOf(order));
    assertEquals(LEFT_ON_POST + ORDERED_GRAMS, gramsOnPost(listingId));
  }

  @Test
  void ordersNotOverdueStayPlaced() {
    setTimeoutDays(TIMEOUT_DAYS);
    long sellerId = listingSupport.directSeller();
    long buyerId = products.saveUser(false);
    long listingId = newPost(sellerId, LEFT_ON_POST);
    Duration justInTime = Duration.ofDays(TIMEOUT_DAYS).minusMinutes(1);
    long order =
        newOrder(sellerId, buyerId, listingId, OrderStatus.PLACED, NOW.minus(justInTime));

    expiry.expireOverdue();

    assertEquals(OrderStatus.PLACED, statusOf(order));
    assertEquals(LEFT_ON_POST, gramsOnPost(listingId));
  }

  private long newPost(long sellerId, long gramsOnPost) {
    stocks.set(sellerId, ProductCode.RAW_NEST.name(), stockRequest("1000", QuantityUnit.G));
    return listings.create(sellerId, postRequest("Post",
        lineOf("RAW_NEST", RAW_PRICE, String.valueOf(gramsOnPost), QuantityUnit.G))).getId();
  }

  private long newOrder(long sellerId, long buyerId, long listingId, OrderStatus status,
      Instant createdAt) {
    CustomerOrder order = new CustomerOrder();
    order.setBuyerId(buyerId);
    order.setSellerId(sellerId);
    order.setStatus(status);
    order.setTotalAmount(LINE_TOTAL);
    order.setDeliveryAddress(ADDRESS);
    order.setPhone(PHONE);
    order.setCreatedAt(createdAt);
    order.setUpdatedAt(createdAt);
    OrderLine line = new OrderLine(listingId, "Post", ProductCode.RAW_NEST, PRICE, ORDERED_GRAMS,
        false, false, LINE_TOTAL);
    line.setCustomerOrder(order);
    order.getLines().add(line);
    return orders.save(order).getId();
  }

  private OrderStatus statusOf(long orderId) {
    return orders.findById(orderId).get().getStatus();
  }

  private long gramsOnPost(long listingId) {
    return listingLines.findById(new ListingLineId(listingId, ProductCode.RAW_NEST))
        .get()
        .getGrams();
  }

  private void setTimeoutDays(Integer days) {
    PlatformSetting setting =
        settings.findById(SettingKey.ORDER_CONFIRM_TIMEOUT_DAYS.getCode()).get();
    setting.setSettingValue(days);
    settings.save(setting);
  }

  private void revokeSeller(long sellerId) {
    AppUser seller = users.findById(sellerId).get();
    seller.setSeller(false);
    users.save(seller);
  }
}
