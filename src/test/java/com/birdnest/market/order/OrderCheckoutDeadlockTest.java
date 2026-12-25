package com.birdnest.market.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.product.entity.ProductCode;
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
import org.springframework.test.web.servlet.MvcResult;

/**
 * Flow 3 of CR-5 (checkout with two sellers at the same time). Two checkouts start at the same
 * time, many rounds, with fresh data in each round. Each post line holds 100 g, and each buyer
 * wants 100 g of each post, so only one checkout can succeed. No request may give 500. The test
 * has no transaction, so each request commits on its own.
 */
class OrderCheckoutDeadlockTest extends PostgresTestBase {

  private static final int ROUNDS = 20;
  private static final String POST_GRAMS = "100";
  private static final long LINE_GRAMS = 100L;
  private static final long ORDER_GRAMS = 100L;
  private static final String CHECKOUT_BODY = "{}";
  private static final long WAIT_SECONDS = 30L;
  private static final String OK = "OK";
  private static final String LINE_NOT_ENOUGH = "ORD-003";
  private static final long LINE_EMPTY = 0L;

  private final OrderTestSupport support;
  private final CheckoutTestSupport checkout;

  @Autowired
  OrderCheckoutDeadlockTest(OrderTestSupport support, CheckoutTestSupport checkout) {
    this.support = support;
    this.checkout = checkout;
  }

  /**
   * Buyer 1 has the cart seller A, then seller B. Buyer 2 has the cart seller B, then seller A.
   * The two checkouts lock the sellers in opposite order if the code does not sort them.
   */
  @Test
  void buyersWithOppositeSellerOrderNeverDeadlock() throws Exception {
    for (int round = 0; round < ROUNDS; round++) {
      OrderTestSupport.Post postA = support.newPost(POST_GRAMS, null);
      OrderTestSupport.Post postB = support.newPost(POST_GRAMS, null);
      OrderTestSupport.Buyer first = support.newBuyer();
      OrderTestSupport.Buyer second = support.newBuyer();
      support.putCartItem(first, postA, ProductCode.RAW_NEST, ORDER_GRAMS);
      support.putCartItem(first, postB, ProductCode.RAW_NEST, ORDER_GRAMS);
      support.putCartItem(second, postB, ProductCode.RAW_NEST, ORDER_GRAMS);
      support.putCartItem(second, postA, ProductCode.RAW_NEST, ORDER_GRAMS);

      List<String> outcomes = checkoutAtOnce(first, second);

      assertEquals(Arrays.asList(OK, LINE_NOT_ENOUGH), sorted(outcomes));
      // One order took the grams of both posts. Each line is now empty.
      assertEquals(LINE_GRAMS - ORDER_GRAMS,
          support.postGrams(postA.listingId(), ProductCode.RAW_NEST));
      assertEquals(LINE_GRAMS - ORDER_GRAMS,
          support.postGrams(postB.listingId(), ProductCode.RAW_NEST));
    }
  }

  /**
   * User X is a seller (post X) and also a buyer, and its cart holds seller A. User Y has a cart
   * with seller X and seller A. X has a lower user ID than A. Only one checkout can take the grams
   * of post A.
   */
  @Test
  void sellerWhoIsBuyerAndBuyerWithBothSellersNeverDeadlock() throws Exception {
    for (int round = 0; round < ROUNDS; round++) {
      OrderTestSupport.Post postX = support.newPost(POST_GRAMS, null);
      OrderTestSupport.Post postA = support.newPost(POST_GRAMS, null);
      assertTrue(postX.sellerId() < postA.sellerId());
      OrderTestSupport.Buyer x = support.sellerAsBuyer(postX);
      OrderTestSupport.Buyer y = support.newBuyer();
      support.putCartItem(x, postA, ProductCode.RAW_NEST, ORDER_GRAMS);
      support.putCartItem(y, postX, ProductCode.RAW_NEST, ORDER_GRAMS);
      support.putCartItem(y, postA, ProductCode.RAW_NEST, ORDER_GRAMS);

      List<String> outcomes = checkoutAtOnce(x, y);

      assertEquals(Arrays.asList(OK, LINE_NOT_ENOUGH), sorted(outcomes));
      // Post A is empty in both cases. Post X keeps its grams when X wins, because Y took them.
      boolean winnerIsX = OK.equals(outcomes.get(0));
      assertEquals(LINE_EMPTY, support.postGrams(postA.listingId(), ProductCode.RAW_NEST));
      assertEquals(winnerIsX ? LINE_GRAMS : LINE_GRAMS - ORDER_GRAMS,
          support.postGrams(postX.listingId(), ProductCode.RAW_NEST));
    }
  }

  /**
   * Starts one checkout for each buyer at the same time and returns the outcomes, in the order of
   * the buyers.
   *
   * @param buyers the buyers
   * @return the outcome of each checkout: {@code OK} or the error code
   * @throws Exception when a checkout fails
   */
  private List<String> checkoutAtOnce(OrderTestSupport.Buyer... buyers) throws Exception {
    CountDownLatch start = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(buyers.length);
    try {
      List<Future<String>> results = new ArrayList<>();
      for (OrderTestSupport.Buyer buyer : buyers) {
        results.add(pool.submit(() -> checkoutWhenStarted(buyer, start)));
      }
      start.countDown();
      List<String> outcomes = new ArrayList<>();
      for (Future<String> result : results) {
        outcomes.add(result.get(WAIT_SECONDS, TimeUnit.SECONDS));
      }
      return outcomes;
    } finally {
      pool.shutdownNow();
    }
  }

  private String checkoutWhenStarted(OrderTestSupport.Buyer buyer, CountDownLatch start)
      throws Exception {
    start.await();
    MvcResult result = checkout.checkout(buyer.token(), CHECKOUT_BODY).andReturn();
    return support.outcomeOf(result);
  }

  private static List<String> sorted(List<String> values) {
    List<String> copy = new ArrayList<>(values);
    Collections.sort(copy);
    return copy;
  }
}
