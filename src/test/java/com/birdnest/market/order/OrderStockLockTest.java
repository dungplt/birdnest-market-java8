package com.birdnest.market.order;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
 * Flow 3 of CR-5 (two buyers, last grams). Two buyers order the last 500 g of a post at the same
 * time. Only one order may succeed. The test has no transaction, so each request commits on its
 * own.
 */
class OrderStockLockTest extends PostgresTestBase {

  private static final String POST_GRAMS = "500";
  private static final long ORDER_GRAMS = 500L;
  private static final String CHECKOUT_BODY = "{}";
  private static final int BUYERS = 2;
  private static final long WAIT_SECONDS = 30L;
  private static final String OK = "OK";
  private static final String LINE_NOT_ENOUGH = "ORD-003";
  private static final long LINE_EMPTY = 0L;

  private final OrderTestSupport support;
  private final CheckoutTestSupport checkout;

  @Autowired
  OrderStockLockTest(OrderTestSupport support, CheckoutTestSupport checkout) {
    this.support = support;
    this.checkout = checkout;
  }

  @Test
  void twoBuyersOfTheLastGramsOneOrderSucceedsAndOtherGetsOrd003() throws Exception {
    OrderTestSupport.Post post = support.newPost(POST_GRAMS, null);
    List<OrderTestSupport.Buyer> buyers = Arrays.asList(support.newBuyer(), support.newBuyer());
    for (OrderTestSupport.Buyer buyer : buyers) {
      support.putCartItem(buyer, post, ProductCode.RAW_NEST, ORDER_GRAMS);
    }
    CountDownLatch start = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(BUYERS);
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
      Collections.sort(outcomes);

      assertEquals(Arrays.asList(OK, LINE_NOT_ENOUGH), outcomes);
      assertEquals(LINE_EMPTY,
          support.postGrams(post.listingId(), ProductCode.RAW_NEST));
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
}
