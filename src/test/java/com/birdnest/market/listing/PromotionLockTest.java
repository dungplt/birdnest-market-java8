package com.birdnest.market.listing;

import static com.birdnest.market.listing.ListingTestSupport.lineOf;
import static com.birdnest.market.listing.ListingTestSupport.postRequest;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.QuantityUnit;
import com.birdnest.market.listing.dto.PromotionRequest;
import com.birdnest.market.listing.dto.PromotionResponse;
import com.birdnest.market.listing.service.PromotionService;
import com.birdnest.market.listing.service.PublicListingService;
import com.birdnest.market.listing.service.SellerListingService;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * A seller edit and an admin promotion of one post at the same time. The edit writes all columns
 * of the post, so without the seller lock of the admin write one of the two changes is lost. The
 * test has no transaction of its own.
 */
class PromotionLockTest extends PostgresTestBase {

  private static final String RAW = "RAW_NEST";
  private static final String PRICE = "1800000";
  private static final int PRIORITY = 50;
  private static final long BLOCK_SECONDS = 3L;
  private static final long WAIT_SECONDS = 30L;

  private final SellerListingService sellerListings;
  private final PublicListingService publicListings;
  private final PromotionService promotions;
  private final ListingTestSupport support;
  private final PlatformTransactionManager transactions;

  @Autowired
  PromotionLockTest(SellerListingService sellerListings, PublicListingService publicListings,
      PromotionService promotions, ListingTestSupport support,
      PlatformTransactionManager transactions) {
    this.sellerListings = sellerListings;
    this.publicListings = publicListings;
    this.promotions = promotions;
    this.support = support;
    this.transactions = transactions;
  }

  @Test
  void sellerEditDoesNotLoseThePriority() throws Exception {
    long sellerId = support.directSeller();
    long postId = sellerListings.create(sellerId,
        postRequest("Before", lineOf(RAW, PRICE, "0", QuantityUnit.G))).getId();
    ExecutorService pool = Executors.newSingleThreadExecutor();
    try {
      Future<PromotionResponse> promotion = new TransactionTemplate(transactions)
          .execute(status -> {
            sellerListings.update(sellerId, postId,
                postRequest("After", lineOf(RAW, PRICE, "0", QuantityUnit.G)));
            Future<PromotionResponse> admin = pool.submit(() -> promote(postId));
            // The edit is not committed yet: the promotion must wait for the seller lock.
            waitBriefly(admin);
            return admin;
          });
      promotion.get(WAIT_SECONDS, TimeUnit.SECONDS);

      assertEquals("After", publicListings.detail(postId).getTitle());
      assertEquals(PRIORITY, asAdmin().get(postId).getPriority());
    } finally {
      SecurityContextHolder.clearContext();
      pool.shutdownNow();
    }
  }

  private static void waitBriefly(Future<?> future) {
    try {
      future.get(BLOCK_SECONDS, TimeUnit.SECONDS);
    } catch (TimeoutException ex) {
      // Expected: the promotion waits for the lock.
      return;
    } catch (Exception ex) {
      throw new IllegalStateException(ex);
    }
  }

  private PromotionService asAdmin() {
    SecurityContextHolder.getContext().setAuthentication(
        new TestingAuthenticationToken("admin", null, "ROLE_ADMIN"));
    return promotions;
  }

  private PromotionResponse promote(long postId) {
    PromotionRequest request = new PromotionRequest();
    request.setPriority(BigDecimal.valueOf(PRIORITY));
    request.setSpecialTags(Collections.emptyList());
    try {
      return asAdmin().update(1L, postId, request);
    } finally {
      SecurityContextHolder.clearContext();
    }
  }
}
