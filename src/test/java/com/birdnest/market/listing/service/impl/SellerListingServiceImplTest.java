package com.birdnest.market.listing.service.impl;

import static com.birdnest.market.listing.ListingTestSupport.lineOf;
import static com.birdnest.market.listing.ListingTestSupport.postRequest;
import static com.birdnest.market.listing.ListingTestSupport.stockRequest;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.PageResponse;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.QuantityUnit;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.listing.dto.PostResponse;
import com.birdnest.market.listing.service.SellerListingService;
import com.birdnest.market.product.service.SellerStockService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Service tests of {@link SellerListingServiceImpl}. */
class SellerListingServiceImplTest extends PostgresTestBase {

  private static final String RAW = "RAW_NEST";
  private static final String CLEANED = "CLEANED_NEST";
  private static final String RAW_PRICE = "1800000";
  private static final String CLEANED_PRICE = "2700000";
  private static final long RAW_PRICE_VALUE = 1800000L;
  private static final long GRAMS_500 = 500L;
  private static final int TWO_LINES = 2;

  private final SellerListingService listings;
  private final SellerStockService stocks;
  private final ListingTestSupport support;

  @Autowired
  SellerListingServiceImplTest(SellerListingService listings, SellerStockService stocks,
      ListingTestSupport support) {
    this.listings = listings;
    this.stocks = stocks;
    this.support = support;
  }

  @Test
  void createStoresPostAndLines() {
    long sellerId = support.directSeller();
    stocks.set(sellerId, RAW, stockRequest("1", QuantityUnit.KG));

    PostResponse post = listings.create(sellerId, postRequest("Service post",
        lineOf(RAW, RAW_PRICE, "500", QuantityUnit.G)));

    assertTrue(post.isActive());
    assertEquals(1, post.getLines().size());
    assertEquals(GRAMS_500, post.getLines().get(0).getQuantity().getGrams());
    PageResponse<PostResponse> own = listings.listOwn(sellerId, null, null);
    assertEquals(1, own.getItems().size());
  }

  @Test
  void editReplacesLinesInPlace() {
    long sellerId = support.directSeller();
    stocks.set(sellerId, RAW, stockRequest("1000", QuantityUnit.G));
    stocks.set(sellerId, CLEANED, stockRequest("1000", QuantityUnit.G));
    PostResponse post = listings.create(sellerId, postRequest("Two",
        lineOf(RAW, RAW_PRICE, "500", QuantityUnit.G),
        lineOf(CLEANED, CLEANED_PRICE, "200", QuantityUnit.G)));

    PostResponse dropped = listings.update(sellerId, post.getId(), postRequest("Two",
        lineOf(CLEANED, CLEANED_PRICE, "200", QuantityUnit.G)));
    assertEquals(1, dropped.getLines().size());
    assertEquals(CLEANED, dropped.getLines().get(0).getProductCode());

    PostResponse both = listings.update(sellerId, post.getId(), postRequest("Two",
        lineOf(RAW, RAW_PRICE, "300", QuantityUnit.G),
        lineOf(CLEANED, CLEANED_PRICE, "200", QuantityUnit.G)));
    assertEquals(TWO_LINES, both.getLines().size());
    assertEquals(RAW_PRICE_VALUE, both.getLines().get(0).getPricePer100g());
  }

  @Test
  void setActiveOfOtherSellerIsNotFound() {
    long owner = support.directSeller();
    long other = support.directSeller();
    stocks.set(owner, RAW, stockRequest("1000", QuantityUnit.G));
    PostResponse post = listings.create(owner, postRequest("Owned",
        lineOf(RAW, RAW_PRICE, "500", QuantityUnit.G)));

    BusinessException ex = assertThrows(BusinessException.class,
        () -> listings.setActive(other, post.getId(), false));

    assertEquals(ErrorCode.LISTING_NOT_FOUND, ex.getErrorCode());
    assertTrue(listings.listOwn(owner, null, null).getItems().get(0).isActive());
    assertEquals(0, listings.listOwn(other, null, null).getItems().size());
  }
}
