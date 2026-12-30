package com.birdnest.market.listing;

import static com.birdnest.market.listing.ListingTestSupport.lineOf;
import static com.birdnest.market.listing.ListingTestSupport.postRequest;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.QuantityUnit;
import com.birdnest.market.listing.dto.PostRequest;
import com.birdnest.market.listing.dto.PostResponse;
import com.birdnest.market.listing.dto.PromotionChangeResponse;
import com.birdnest.market.listing.dto.TagRequest;
import com.birdnest.market.listing.dto.TagUpdateRequest;
import com.birdnest.market.listing.service.PromotionChangeService;
import com.birdnest.market.listing.service.SellerListingService;
import com.birdnest.market.listing.service.TagService;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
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
 * The lock of a tag update. Two updates wait for each other, so each record has the right values
 * before. A seller's edit that puts the tag on a post does not wait. The test has no transaction
 * of its own.
 */
class TagLockTest extends PostgresTestBase {

  private static final long ADMIN_ID = 1L;
  private static final long BLOCK_SECONDS = 3L;
  private static final long WAIT_SECONDS = 30L;

  private final TagService tags;
  private final PromotionChangeService changes;
  private final SellerListingService sellerListings;
  private final ListingTestSupport support;
  private final PlatformTransactionManager transactions;

  @Autowired
  TagLockTest(TagService tags, PromotionChangeService changes,
      SellerListingService sellerListings, ListingTestSupport support,
      PlatformTransactionManager transactions) {
    this.tags = tags;
    this.changes = changes;
    this.sellerListings = sellerListings;
    this.support = support;
    this.transactions = transactions;
  }

  @Test
  void tagUpdatesWaitForEachOther() throws Exception {
    String code = newTag();
    ExecutorService pool = Executors.newSingleThreadExecutor();
    try {
      Future<?> second = new TransactionTemplate(transactions).execute(status -> {
        asAdmin(() -> tags.update(ADMIN_ID, code, change("first")));
        Future<?> other = pool.submit(
            () -> asAdmin(() -> tags.update(ADMIN_ID, code, change("second"))));
        assertTrue(!finishes(other, BLOCK_SECONDS), "the second update must wait");
        return other;
      });
      second.get(WAIT_SECONDS, TimeUnit.SECONDS);

      asAdmin(() -> {
        List<PromotionChangeResponse> records =
            changes.list(null, code, null, null).getItems();
        assertTrue(records.get(0).getBefore().startsWith("nameVi=\"first\","));
        assertTrue(records.get(0).getAfter().startsWith("nameVi=\"second\","));
      });
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void tagUpdateDoesNotBlockSellerEdit() throws Exception {
    String code = newTag();
    long sellerId = support.directSeller();
    PostRequest request = postRequest("Tagged",
        lineOf("RAW_NEST", "1800000", "0", QuantityUnit.G));
    request.setTags(Collections.singletonList(code));
    ExecutorService pool = Executors.newSingleThreadExecutor();
    try {
      Future<PostResponse> edit = new TransactionTemplate(transactions).execute(status -> {
        asAdmin(() -> tags.update(ADMIN_ID, code, change("held")));
        Future<PostResponse> seller =
            pool.submit(() -> sellerListings.create(sellerId, request));
        assertTrue(finishes(seller, WAIT_SECONDS), "the seller must not wait");
        return seller;
      });
      assertEquals(1, edit.get().getTags().size());
    } finally {
      pool.shutdownNow();
    }
  }

  private String newTag() {
    String code = "T" + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
    TagRequest request = new TagRequest();
    request.setCode(code);
    request.setNameVi("start");
    request.setNameEn("Name");
    request.setSpecial(false);
    asAdmin(() -> tags.create(ADMIN_ID, request));
    return code;
  }

  private static TagUpdateRequest change(String nameVi) {
    TagUpdateRequest request = new TagUpdateRequest();
    request.setNameVi(nameVi);
    request.setNameEn("Name");
    request.setActive(true);
    return request;
  }

  private static boolean finishes(Future<?> future, long seconds) {
    try {
      future.get(seconds, TimeUnit.SECONDS);
      return true;
    } catch (TimeoutException ex) {
      return false;
    } catch (Exception ex) {
      throw new IllegalStateException(ex);
    }
  }

  private static void asAdmin(Runnable action) {
    SecurityContextHolder.getContext().setAuthentication(
        new TestingAuthenticationToken("admin", null, "ROLE_ADMIN"));
    try {
      action.run();
    } finally {
      SecurityContextHolder.clearContext();
    }
  }
}
