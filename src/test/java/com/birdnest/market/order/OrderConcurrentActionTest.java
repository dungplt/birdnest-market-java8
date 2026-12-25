package com.birdnest.market.order;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.product.entity.ProductCode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Two actions on the same PLACED order at the same time. Exactly one action succeeds, the other
 * gets ORD-002, and the held grams come back only once. The test has no transaction, so each
 * request commits on its own.
 */
class OrderConcurrentActionTest extends PostgresTestBase {

  private static final String POST_GRAMS = "500";
  private static final String ORDER_GRAMS = "300";
  private static final long POST_AFTER_GIVE_BACK = 500L;
  private static final int THREADS = 2;
  private static final long WAIT_SECONDS = 30L;
  private static final String OK = "OK";
  private static final String ORD_002 = "ORD-002";

  private final OrderTestSupport support;

  @Autowired
  OrderConcurrentActionTest(OrderTestSupport support) {
    this.support = support;
  }

  @Test
  void buyerCancelAndSellerRejectOfSameOrderGiveGramsBackOnce() throws Exception {
    OrderTestSupport.Post post = support.newPost(POST_GRAMS, null);
    OrderTestSupport.Buyer buyer = support.newBuyer();
    long orderId = support.placeLine(buyer, post, ORDER_GRAMS);

    List<String> outcomes = race(
        () -> support.outcomeOf(support.cancelOrder(buyer.token(), orderId).andReturn()),
        () -> support.outcomeOf(
            support.sellerAction(post.sellerToken(), orderId, "reject").andReturn()));

    assertEquals(Arrays.asList(OK, ORD_002), outcomes);
    assertEquals(POST_AFTER_GIVE_BACK,
        support.postGrams(post.listingId(), ProductCode.RAW_NEST));
  }

  @Test
  void twoBuyerCancelsOfSameOrderGiveGramsBackOnce() throws Exception {
    OrderTestSupport.Post post = support.newPost(POST_GRAMS, null);
    OrderTestSupport.Buyer buyer = support.newBuyer();
    long orderId = support.placeLine(buyer, post, ORDER_GRAMS);

    List<String> outcomes = race(
        () -> support.outcomeOf(support.cancelOrder(buyer.token(), orderId).andReturn()),
        () -> support.outcomeOf(support.cancelOrder(buyer.token(), orderId).andReturn()));

    assertEquals(Arrays.asList(OK, ORD_002), outcomes);
    assertEquals(POST_AFTER_GIVE_BACK,
        support.postGrams(post.listingId(), ProductCode.RAW_NEST));
  }

  /**
   * Starts two actions at the same time and returns their outcomes, sorted.
   *
   * @param first the first action
   * @param second the second action
   * @return the two outcomes, sorted
   * @throws Exception when an action fails
   */
  private List<String> race(Callable<String> first, Callable<String> second) throws Exception {
    CountDownLatch start = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(THREADS);
    try {
      List<Future<String>> results = new ArrayList<>();
      for (Callable<String> action : Arrays.asList(first, second)) {
        results.add(pool.submit(() -> {
          start.await();
          return action.call();
        }));
      }
      start.countDown();
      List<String> outcomes = new ArrayList<>();
      for (Future<String> result : results) {
        outcomes.add(result.get(WAIT_SECONDS, TimeUnit.SECONDS));
      }
      Collections.sort(outcomes);
      return outcomes;
    } finally {
      pool.shutdownNow();
    }
  }
}
