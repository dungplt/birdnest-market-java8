package com.birdnest.market.listing.service.impl;

import static com.birdnest.market.listing.ListingTestSupport.lineOf;
import static com.birdnest.market.listing.ListingTestSupport.postRequest;
import static com.birdnest.market.listing.ListingTestSupport.stockRequest;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.QuantityUnit;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.listing.dto.PostFilter;
import com.birdnest.market.listing.dto.PostResponse;
import com.birdnest.market.listing.dto.StoreResponse;
import com.birdnest.market.listing.dto.SummaryResponse;
import com.birdnest.market.listing.service.PublicListingService;
import com.birdnest.market.listing.service.SellerListingService;
import com.birdnest.market.product.service.SellerStockService;
import java.util.Collections;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Service tests of {@link PublicListingServiceImpl}. */
class PublicListingServiceImplTest extends PostgresTestBase {

  private static final String RAW = "RAW_NEST";
  private static final String CLEANED = "CLEANED_NEST";
  private static final String RAW_PRICE = "1800000";
  private static final String CLEANED_PRICE = "2700000";
  private static final long RAW_PRICE_VALUE = 1800000L;
  private static final long CLEANED_PRICE_VALUE = 2700000L;
  private static final String HUNDRED = "100";
  private static final String FIVE_HUNDRED = "500";
  private static final String THOUSAND = "1000";
  private static final String ZERO = "0";
  private static final int TWO_ITEMS = 2;
  private static final int MANY_CODES = 70_000;
  private static final String PROVINCE_HANOI = "01";
  private static final long MISSING_ID = Long.MAX_VALUE;
  private static final PostFilter ALL = new PostFilter(null, null, null, null, null);

  private final PublicListingService publicListings;
  private final SellerListingService sellerListings;
  private final SellerStockService stocks;
  private final ListingTestSupport support;
  private final AppUserRepository users;
  private final MutableClock clock;

  @Autowired
  PublicListingServiceImplTest(PublicListingService publicListings,
      SellerListingService sellerListings, SellerStockService stocks,
      ListingTestSupport support, AppUserRepository users, MutableClock clock) {
    this.publicListings = publicListings;
    this.sellerListings = sellerListings;
    this.stocks = stocks;
    this.support = support;
    this.users = users;
    this.clock = clock;
  }

  @BeforeEach
  void useRealClock() {
    // Other tests may leave a fixed clock. The post of this test must be the newest one.
    clock.reset();
  }

  @Test
  void listShowsPriceAndStockOfEachPost() {
    long sellerId = support.directSeller();
    stocks.set(sellerId, RAW, stockRequest(THOUSAND, QuantityUnit.G));
    stocks.set(sellerId, CLEANED, stockRequest(THOUSAND, QuantityUnit.G));
    PostResponse raw = sellerListings.create(sellerId, postRequest("Raw",
        lineOf(RAW, RAW_PRICE, FIVE_HUNDRED, QuantityUnit.G)));

    SummaryResponse item = publicListings.list(ALL, null, null).getItems().get(0);

    assertEquals(raw.getId(), item.getId());
    assertEquals(RAW_PRICE_VALUE, item.getPriceFrom());
    assertEquals(RAW_PRICE_VALUE, item.getPriceTo());
    assertFalse(item.isOutOfStock());
    assertTrue(item.getImages().isEmpty());
    assertEquals(sellerId, item.getSeller().getId());

    PostResponse empty = sellerListings.create(sellerId, postRequest("Empty",
        lineOf(CLEANED, CLEANED_PRICE, ZERO, QuantityUnit.G)));

    SummaryResponse emptyItem = publicListings.list(ALL, null, null).getItems().get(0);

    assertEquals(empty.getId(), emptyItem.getId());
    assertEquals(CLEANED_PRICE_VALUE, emptyItem.getPriceFrom());
    assertEquals(CLEANED_PRICE_VALUE, emptyItem.getPriceTo());
    assertTrue(emptyItem.isOutOfStock());
  }

  @Test
  void listUnknownProvinceIsRejected() {
    PostFilter filter = new PostFilter(null, null, Collections.singletonList("999"), null, null);

    BusinessException ex = assertThrows(BusinessException.class,
        () -> publicListings.list(filter, null, null));

    assertEquals(ErrorCode.LOCATION_INVALID, ex.getErrorCode());
  }

  @Test
  void listRepeatedProvinceCountsOnce() {
    // PostgreSQL refuses a query with this many parameters, so each copy must not be one.
    PostFilter filter = new PostFilter(null, null,
        Collections.nCopies(MANY_CODES, PROVINCE_HANOI), null, null);

    assertDoesNotThrow(() -> publicListings.list(filter, null, null));
  }

  @Test
  void storeNameFallsBackToStoreIdWithoutApprovedRequest() {
    long sellerId = support.directSeller();

    StoreResponse store = publicListings.store(sellerId, null, null, null, null);

    assertEquals("Store " + sellerId, store.getSeller().getName());
    assertEquals(0, store.getSeller().getListingCount());
    assertTrue(store.getListings().getItems().isEmpty());
  }

  @Test
  void storeCountsAllPublicPostsWhenFiltered() {
    long sellerId = support.directSeller();
    stocks.set(sellerId, RAW, stockRequest(THOUSAND, QuantityUnit.G));
    stocks.set(sellerId, CLEANED, stockRequest(THOUSAND, QuantityUnit.G));
    sellerListings.create(sellerId, postRequest("Raw",
        lineOf(RAW, RAW_PRICE, HUNDRED, QuantityUnit.G)));
    sellerListings.create(sellerId, postRequest("Cleaned",
        lineOf(CLEANED, CLEANED_PRICE, HUNDRED, QuantityUnit.G)));

    StoreResponse raw = publicListings.store(sellerId, RAW, null, null, null);

    assertEquals(TWO_ITEMS, raw.getSeller().getListingCount());
    assertEquals(1, raw.getListings().getTotalElements());
    assertEquals(1, raw.getListings().getItems().size());
  }

  @Test
  void storeUnknownProductCodeIsRejected() {
    long sellerId = support.directSeller();

    BusinessException ex = assertThrows(BusinessException.class,
        () -> publicListings.store(sellerId, "CARROT", null, null, null));

    assertEquals(ErrorCode.PRODUCT_NOT_FOUND, ex.getErrorCode());
  }

  @Test
  void storeOfLockedSellerIsNotFound() {
    long sellerId = support.directSeller();
    AppUser user = users.findById(sellerId).orElseThrow(IllegalStateException::new);
    user.setLocked(true);
    users.save(user);

    BusinessException ex = assertThrows(BusinessException.class,
        () -> publicListings.store(sellerId, null, null, null, null));

    assertEquals(ErrorCode.STORE_NOT_FOUND, ex.getErrorCode());
  }

  @Test
  void detailOfMissingPostIsNotFound() {
    BusinessException ex = assertThrows(BusinessException.class,
        () -> publicListings.detail(MISSING_ID));

    assertEquals(ErrorCode.LISTING_NOT_FOUND, ex.getErrorCode());
  }
}
