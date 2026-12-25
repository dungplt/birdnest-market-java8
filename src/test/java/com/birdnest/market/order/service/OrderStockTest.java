package com.birdnest.market.order.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.listing.entity.ListingLine;
import com.birdnest.market.listing.entity.ListingLineId;
import com.birdnest.market.listing.repository.ListingLineRepository;
import com.birdnest.market.order.entity.CustomerOrder;
import com.birdnest.market.order.entity.OrderLine;
import com.birdnest.market.product.entity.ProductCode;
import com.birdnest.market.product.repository.SellerStockRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Unit tests of the grams moves of an order, with mocked data access. */
class OrderStockTest {

  private static final long SELLER_ID = 7L;
  private static final long LISTING_ID = 12L;
  private static final long OTHER_LISTING_ID = 13L;
  private static final long PRICE = 1800000L;
  private static final long RAW_POST_GRAMS = 500L;
  private static final long CLEANED_POST_GRAMS = 0L;
  private static final long RAW_ORDERED_GRAMS = 300L;
  private static final long CLEANED_ORDERED_GRAMS = 200L;
  private static final long RAW_AFTER_GIVE_BACK = 800L;
  private static final long CLEANED_AFTER_GIVE_BACK = 200L;
  private static final long GRAMS_BELOW_MAX = 100L;
  private static final String RAW = "RAW_NEST";
  private static final String CLEANED = "CLEANED_NEST";
  private static final Instant NOW = Instant.parse("2026-12-15T03:00:00Z");

  private final ListingLineRepository listingLines = mock(ListingLineRepository.class);
  private final SellerStockRepository sellerStocks = mock(SellerStockRepository.class);
  private final OrderStock stock =
      new OrderStock(listingLines, sellerStocks, Clock.fixed(NOW, ZoneOffset.UTC));

  @Test
  void giveBackAddsGramsToExistingLines() {
    ListingLine raw = new ListingLine(ProductCode.RAW_NEST, PRICE, RAW_POST_GRAMS);
    ListingLine cleaned = new ListingLine(ProductCode.CLEANED_NEST, PRICE, CLEANED_POST_GRAMS);
    when(listingLines.findById(new ListingLineId(LISTING_ID, ProductCode.RAW_NEST)))
        .thenReturn(Optional.of(raw));
    when(listingLines.findById(new ListingLineId(LISTING_ID, ProductCode.CLEANED_NEST)))
        .thenReturn(Optional.of(cleaned));

    stock.giveBack(order());

    assertEquals(RAW_AFTER_GIVE_BACK, raw.getGrams());
    assertEquals(CLEANED_AFTER_GIVE_BACK, cleaned.getGrams());
  }

  @Test
  void giveBackAddsGramsToLinesOfEachPost() {
    ListingLine raw = new ListingLine(ProductCode.RAW_NEST, PRICE, 0L);
    ListingLine cleaned = new ListingLine(ProductCode.CLEANED_NEST, PRICE, 0L);
    when(listingLines.findById(new ListingLineId(LISTING_ID, ProductCode.RAW_NEST)))
        .thenReturn(Optional.of(raw));
    when(listingLines.findById(new ListingLineId(OTHER_LISTING_ID, ProductCode.CLEANED_NEST)))
        .thenReturn(Optional.of(cleaned));
    CustomerOrder order = new CustomerOrder();
    order.setSellerId(SELLER_ID);
    addLine(order, new OrderLine(LISTING_ID, "Post", ProductCode.RAW_NEST, PRICE,
        RAW_ORDERED_GRAMS, false, true, 1L));
    addLine(order, new OrderLine(OTHER_LISTING_ID, "Other", ProductCode.CLEANED_NEST, PRICE,
        CLEANED_ORDERED_GRAMS, true, false, 1L));

    stock.giveBack(order);

    assertEquals(RAW_ORDERED_GRAMS, raw.getGrams());
    assertEquals(CLEANED_ORDERED_GRAMS, cleaned.getGrams());
  }

  @Test
  void giveBackStopsAtTheMaximum() {
    ListingLine raw = new ListingLine(ProductCode.RAW_NEST, PRICE,
        ValidationLimits.STOCK_GRAMS_MAX - GRAMS_BELOW_MAX);
    when(listingLines.findById(new ListingLineId(LISTING_ID, ProductCode.RAW_NEST)))
        .thenReturn(Optional.of(raw));

    stock.giveBack(order());

    assertEquals(ValidationLimits.STOCK_GRAMS_MAX, raw.getGrams());
  }

  @Test
  void giveBackSkipsRemovedLine() {
    ListingLineId rawKey = new ListingLineId(LISTING_ID, ProductCode.RAW_NEST);
    ListingLineId cleanedKey = new ListingLineId(LISTING_ID, ProductCode.CLEANED_NEST);
    when(listingLines.findById(rawKey)).thenReturn(Optional.empty());
    ListingLine cleaned = new ListingLine(ProductCode.CLEANED_NEST, PRICE, CLEANED_POST_GRAMS);
    when(listingLines.findById(cleanedKey)).thenReturn(Optional.of(cleaned));

    stock.giveBack(order());

    assertEquals(CLEANED_AFTER_GIVE_BACK, cleaned.getGrams());
    verify(listingLines).findById(rawKey);
    verify(listingLines).findById(cleanedKey);
    verifyNoMoreInteractions(listingLines);
  }

  @Test
  void completeLowersSellerStock() {
    when(sellerStocks.decrease(SELLER_ID, RAW, RAW_ORDERED_GRAMS, NOW)).thenReturn(1);
    when(sellerStocks.decrease(SELLER_ID, CLEANED, CLEANED_ORDERED_GRAMS, NOW)).thenReturn(1);

    stock.complete(order());

    verify(sellerStocks).decrease(SELLER_ID, RAW, RAW_ORDERED_GRAMS, NOW);
    verify(sellerStocks).decrease(SELLER_ID, CLEANED, CLEANED_ORDERED_GRAMS, NOW);
  }

  @Test
  void completeFailsWhenSellerStockIsTooLow() {
    when(sellerStocks.decrease(SELLER_ID, RAW, RAW_ORDERED_GRAMS, NOW)).thenReturn(0);

    assertThrows(IllegalStateException.class, () -> stock.complete(order()));
  }

  private static CustomerOrder order() {
    CustomerOrder order = new CustomerOrder();
    order.setSellerId(SELLER_ID);
    addLine(order, new OrderLine(LISTING_ID, "Post", ProductCode.RAW_NEST, PRICE,
        RAW_ORDERED_GRAMS, false, true, 1L));
    addLine(order, new OrderLine(LISTING_ID, "Post", ProductCode.CLEANED_NEST, PRICE,
        CLEANED_ORDERED_GRAMS, true, false, 1L));
    return order;
  }

  private static void addLine(CustomerOrder order, OrderLine line) {
    line.setCustomerOrder(order);
    order.getLines().add(line);
  }
}
