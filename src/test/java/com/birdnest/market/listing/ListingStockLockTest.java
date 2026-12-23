package com.birdnest.market.listing;

import static com.birdnest.market.listing.ListingTestSupport.lineOf;
import static com.birdnest.market.listing.ListingTestSupport.postRequest;
import static com.birdnest.market.listing.ListingTestSupport.stockRequest;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.QuantityUnit;
import com.birdnest.market.listing.dto.PostRequest;
import com.birdnest.market.listing.service.SellerListingService;
import com.birdnest.market.product.entity.ProductCode;
import com.birdnest.market.product.service.SellerStockService;
import com.birdnest.market.product.service.StockCommitments;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Two posts of one seller at the same time, each needing all the stock. Only one may succeed.
 * The test has no transaction, so each request commits on its own.
 */
class ListingStockLockTest extends PostgresTestBase {

  private static final String RAW = "RAW_NEST";
  private static final String PRICE = "1800000";
  private static final String STOCK_TEXT = "1000";
  private static final long STOCK_GRAMS = 1000L;
  private static final int THREADS = 2;
  private static final long WAIT_SECONDS = 30L;
  private static final String OK = "OK";
  private static final String LOST_RACE = "LST-002";

  private final SellerListingService listings;
  private final SellerStockService stocks;
  private final StockCommitments commitments;
  private final ListingTestSupport support;

  @Autowired
  ListingStockLockTest(SellerListingService listings, SellerStockService stocks,
      StockCommitments commitments, ListingTestSupport support) {
    this.listings = listings;
    this.stocks = stocks;
    this.commitments = commitments;
    this.support = support;
  }

  @Test
  void twoConcurrentPostsCannotBothUseAllStock() throws Exception {
    long sellerId = support.directSeller();
    stocks.set(sellerId, RAW, stockRequest(STOCK_TEXT, QuantityUnit.G));
    CountDownLatch start = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(THREADS);
    try {
      List<Future<String>> results = new ArrayList<>();
      for (int i = 0; i < THREADS; i++) {
        results.add(pool.submit(() -> createAllStock(sellerId, start)));
      }
      start.countDown();
      List<String> outcomes = new ArrayList<>();
      for (Future<String> result : results) {
        outcomes.add(result.get(WAIT_SECONDS, TimeUnit.SECONDS));
      }
      Collections.sort(outcomes);

      assertEquals(Arrays.asList(LOST_RACE, OK), outcomes);
      assertEquals(STOCK_GRAMS, commitments.committedGrams(sellerId, ProductCode.RAW_NEST));
    } finally {
      pool.shutdownNow();
    }
  }

  private String createAllStock(long sellerId, CountDownLatch start) throws InterruptedException {
    start.await();
    PostRequest request = postRequest("Race", lineOf(RAW, PRICE, STOCK_TEXT, QuantityUnit.G));
    try {
      listings.create(sellerId, request);
      return OK;
    } catch (BusinessException ex) {
      return ex.getErrorCode().getCode();
    }
  }
}
