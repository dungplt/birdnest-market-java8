package com.birdnest.market.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.account.dto.UpdateProfileRequest;
import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.account.service.AccountService;
import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.order.dto.OrderResponse;
import com.birdnest.market.order.service.OrderService;
import com.birdnest.market.order.service.SellerOrderService;
import com.birdnest.market.product.ProductTestSupport;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Lock tests of the revoked seller (CR-5, revision 4). Each test holds one row in an open
 * transaction, starts a second request that needs the row, and checks the result. The requests
 * run without a surrounding transaction, so each one commits on its own.
 */
class SellerRevokeLockTest extends PostgresTestBase {

  private static final String RAW_POST_GRAMS = "1000";
  private static final String ORDER_GRAMS = "300";
  private static final String TRIP_BODY = "{\"tripLink\":\"https://example.com/trip\"}";
  private static final String CONFIRM = "confirm";
  private static final String DELIVER = "deliver";
  private static final String SHIPPED_STATUS = "SHIPPING";
  private static final String COMPLETED_STATUS = "COMPLETED";
  private static final String NEW_FULL_NAME = "Renamed Seller";
  private static final String NEW_ADDRESS = "2 Test Street";
  private static final String REVOKE_PATH = "/api/admin/users/{id}/seller/revoke";
  private static final String REVOKE_BODY = "{\"reason\":\"Breaks the rules\"}";
  private static final int TWO_THREADS = 2;
  private static final long RESPONSE_SECONDS = 5L;
  private static final long LATCH_SECONDS = 10L;
  private static final long POLL_MILLIS = 50L;
  private static final String BLOCKED_SESSIONS_SQL = "select count(*) from pg_stat_activity "
      + "where wait_event_type = 'Lock' and datname = current_database()";

  private final MockMvc mockMvc;
  private final ApiTestSupport api;
  private final ProductTestSupport products;
  private final OrderTestSupport support;
  private final OrderService orderService;
  private final SellerOrderService sellerOrderService;
  private final AccountService accountService;
  private final AppUserRepository users;
  private final JdbcTemplate jdbc;
  private final TransactionTemplate transactions;

  @Autowired
  SellerRevokeLockTest(MockMvc mockMvc, ApiTestSupport api, ProductTestSupport products,
      OrderTestSupport support, OrderService orderService,
      SellerOrderService sellerOrderService, AccountService accountService,
      AppUserRepository users, JdbcTemplate jdbc, PlatformTransactionManager transactionManager) {
    this.mockMvc = mockMvc;
    this.api = api;
    this.products = products;
    this.support = support;
    this.orderService = orderService;
    this.sellerOrderService = sellerOrderService;
    this.accountService = accountService;
    this.users = users;
    this.jdbc = jdbc;
    this.transactions = new TransactionTemplate(transactionManager);
  }

  /**
   * R1: a request that completes an order must not wait for the buyer row. Another transaction
   * holds the buyer row. The confirm-receipt must still finish in a few seconds.
   */
  @Test
  void confirmReceiptDoesNotWaitForTheBuyerRow() throws Exception {
    OrderTestSupport.Buyer buyer = support.newBuyer();
    OrderTestSupport.Post post = support.newPost(RAW_POST_GRAMS, null);
    long orderId = support.placeLine(buyer, post, ORDER_GRAMS);
    deliver(post, orderId);
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch released = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(TWO_THREADS);
    try {
      Future<?> holder = pool.submit(() -> transactions.execute(status -> {
        users.lockById(buyer.id());
        locked.countDown();
        await(released);
        return null;
      }));
      await(locked);
      Future<OrderResponse> receipt =
          pool.submit(() -> orderService.confirmReceipt(buyer.id(), orderId));
      try {
        OrderResponse done = receipt.get(RESPONSE_SECONDS, TimeUnit.SECONDS);
        assertEquals(COMPLETED_STATUS, done.getStatus());
      } catch (TimeoutException waited) {
        fail("confirm-receipt waited for the buyer row for more than "
            + RESPONSE_SECONDS + " seconds");
      } finally {
        released.countDown();
      }
      holder.get(RESPONSE_SECONDS, TimeUnit.SECONDS);
    } finally {
      released.countDown();
      pool.shutdownNow();
    }
  }

  /**
   * A revoke notifies the buyers, and it must not wait for a buyer row. A checkout can hold that
   * row while it waits for the seller row, and the two would deadlock.
   */
  @Test
  void revokeDoesNotWaitForTheBuyerRow() throws Exception {
    OrderTestSupport.Buyer buyer = support.newBuyer();
    OrderTestSupport.Post post = support.newPost(RAW_POST_GRAMS, null);
    support.placeLine(buyer, post, ORDER_GRAMS);
    long shipping = support.placeLine(buyer, post, ORDER_GRAMS);
    support.sellerAction(post.sellerToken(), shipping, CONFIRM).andExpect(status().isOk());
    support.shipOrder(post.sellerToken(), shipping, TRIP_BODY).andExpect(status().isOk());
    String admin = api.bearer(products.adminToken());
    ExecutorService pool = Executors.newFixedThreadPool(1);
    try {
      transactions.execute(status -> {
        users.lockById(buyer.id());
        Future<Integer> revoke = pool.submit(() -> mockMvc.perform(
            post(REVOKE_PATH, post.sellerId())
                .header(HttpHeaders.AUTHORIZATION, admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content(REVOKE_BODY)).andReturn().getResponse().getStatus());
        try {
          assertEquals(HttpStatus.OK.value(), revoke.get(RESPONSE_SECONDS, TimeUnit.SECONDS));
        } catch (InterruptedException | ExecutionException | TimeoutException failure) {
          fail("the revoke did not finish while the buyer row was held", failure);
        }
        return null;
      });
    } finally {
      pool.shutdownNow();
    }
  }

  /**
   * R3: a profile save that was open before a revoke must not write back the old seller flag.
   * The save loads the seller, then the revoke commits, then the save commits.
   */
  @Test
  void profileSaveKeepsRevokeMadeMeanwhile() throws Exception {
    OrderTestSupport.Post post = support.newPost(RAW_POST_GRAMS, null);
    long sellerId = post.sellerId();
    UpdateProfileRequest request = new UpdateProfileRequest();
    request.setFullName(NEW_FULL_NAME);
    request.setDefaultAddress(NEW_ADDRESS);
    CountDownLatch saved = new CountDownLatch(1);
    CountDownLatch revoked = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(1);
    try {
      Future<?> save = pool.submit(() -> transactions.execute(status -> {
        accountService.updateProfile(sellerId, request);
        saved.countDown();
        await(revoked);
        return null;
      }));
      await(saved);
      transactions.execute(status -> {
        AppUser seller = users.lockById(sellerId).orElseThrow(IllegalStateException::new);
        seller.setSeller(false);
        users.save(seller);
        return null;
      });
      revoked.countDown();
      save.get(RESPONSE_SECONDS, TimeUnit.SECONDS);
    } finally {
      revoked.countDown();
      pool.shutdownNow();
    }

    assertFalse(users.findById(sellerId).orElseThrow(IllegalStateException::new).isSeller());
  }

  /**
   * R4: a seller action that waited for a revoke must see the new flag and must give 403. The
   * action checks the flag after the lock, so it reads the committed row.
   */
  @Test
  void sellerActionThatWaitedForRevokeReturnsForbidden() throws Exception {
    OrderTestSupport.Buyer buyer = support.newBuyer();
    OrderTestSupport.Post post = support.newPost(RAW_POST_GRAMS, null);
    long sellerId = post.sellerId();
    long orderId = support.placeLine(buyer, post, ORDER_GRAMS);
    CountDownLatch holding = new CountDownLatch(1);
    CountDownLatch clearFlag = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(TWO_THREADS);
    try {
      Future<?> revoke = pool.submit(() -> transactions.execute(status -> {
        AppUser seller = users.lockById(sellerId).orElseThrow(IllegalStateException::new);
        holding.countDown();
        await(clearFlag);
        seller.setSeller(false);
        users.save(seller);
        return null;
      }));
      await(holding);
      Future<OrderResponse> action =
          pool.submit(() -> sellerOrderService.confirm(sellerId, orderId));
      releaseWhenBlocked(clearFlag);
      revoke.get(RESPONSE_SECONDS, TimeUnit.SECONDS);

      ExecutionException failure = assertThrows(ExecutionException.class,
          () -> action.get(RESPONSE_SECONDS, TimeUnit.SECONDS));
      assertEquals(ErrorCode.FORBIDDEN,
          ((BusinessException) failure.getCause()).getErrorCode());
    } finally {
      clearFlag.countDown();
      pool.shutdownNow();
    }
  }

  /** Puts a placed order through confirm, ship, and deliver, as the seller. */
  private void deliver(OrderTestSupport.Post post, long orderId) throws Exception {
    support.sellerAction(post.sellerToken(), orderId, CONFIRM)
        .andExpect(status().isOk());
    support.shipOrder(post.sellerToken(), orderId, TRIP_BODY)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(SHIPPED_STATUS));
    support.sellerAction(post.sellerToken(), orderId, DELIVER)
        .andExpect(status().isOk());
  }

  /** Waits until one request waits for a row lock, then opens the latch that ends the holder. */
  private void releaseWhenBlocked(CountDownLatch latch) throws InterruptedException {
    awaitBlockedRequest();
    latch.countDown();
  }

  /** Waits until one request waits for a row lock in the database. */
  private void awaitBlockedRequest() throws InterruptedException {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(LATCH_SECONDS);
    while (blockedRequests() == 0) {
      if (System.nanoTime() > deadline) {
        fail("no request waited for a row lock");
      }
      Thread.sleep(POLL_MILLIS);
    }
  }

  private int blockedRequests() {
    Integer count = jdbc.queryForObject(BLOCKED_SESSIONS_SQL, Integer.class);
    return count == null ? 0 : count;
  }

  private static void await(CountDownLatch latch) {
    try {
      if (!latch.await(LATCH_SECONDS, TimeUnit.SECONDS)) {
        throw new IllegalStateException("The test step timed out.");
      }
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(interrupted);
    }
  }
}
