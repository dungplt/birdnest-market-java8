package com.birdnest.market.order;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.product.entity.ProductCode;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Flow of CR-5 with a cart of two sellers. The checkout makes one order for each seller. Seller A
 * confirms and ships its order. The buyer cancels the order of seller B while it is PLACED, and
 * the order of seller A is completed. Each step checks the grams and the seller stock of each post.
 */
class CartCheckoutFlowTest extends PostgresTestBase {

  private static final String POST_GRAMS = "500";
  private static final long GRAMS_SELLER_A = 300L;
  private static final long GRAMS_SELLER_B = 200L;
  private static final long POST_A_AFTER_ORDER = 200L;
  private static final long POST_B_AFTER_ORDER = 300L;
  private static final long POST_B_AFTER_CANCEL = 500L;
  private static final long STOCK_BEFORE = 1000L;
  private static final long STOCK_A_AFTER_COMPLETE = 700L;
  private static final int TWO = 2;
  private static final String CHECKOUT_BODY = "{}";
  private static final String TRIP_LINK = "https://maps.example.com/trip/7";
  private static final String SHIP_BODY = "{\"tripLink\":\"" + TRIP_LINK + "\"}";
  private static final String CONFIRM = "confirm";
  private static final String DELIVER = "deliver";
  private static final String JSON_ORDERS = "$.orders";
  private static final String JSON_STATUS = "$.status";

  private final OrderTestSupport support;
  private final CheckoutTestSupport checkout;
  private final ApiTestSupport api;

  @Autowired
  CartCheckoutFlowTest(OrderTestSupport support, CheckoutTestSupport checkout,
      ApiTestSupport api) {
    this.support = support;
    this.checkout = checkout;
    this.api = api;
  }

  @Test
  void cartOfTwoSellersMakesTwoOrdersThatFollowTheirOwnFlows() throws Exception {
    OrderTestSupport.Post postA = support.newPost(POST_GRAMS, null);
    OrderTestSupport.Post postB = support.newPost(POST_GRAMS, null);
    OrderTestSupport.Buyer buyer = support.newBuyer();
    support.putCartItem(buyer, postA, ProductCode.RAW_NEST, GRAMS_SELLER_A);
    support.putCartItem(buyer, postB, ProductCode.RAW_NEST, GRAMS_SELLER_B);

    MvcResult checkedOut = checkout.checkout(buyer.token(), CHECKOUT_BODY)
        .andExpect(status().isCreated())
        .andExpect(jsonPath(JSON_ORDERS, hasSize(TWO)))
        .andReturn();
    long orderA = orderIdOf(checkedOut, postA);
    long orderB = orderIdOf(checkedOut, postB);

    // Both orders are PLACED. The cart is empty. The ordered grams leave the post lines.
    assertEquals(0, support.cartItems(buyer.id()).size());
    expectStatus(buyer, orderA, OrderStatus.PLACED);
    expectStatus(buyer, orderB, OrderStatus.PLACED);
    assertEquals(POST_A_AFTER_ORDER, postGrams(postA));
    assertEquals(POST_B_AFTER_ORDER, postGrams(postB));
    assertEquals(STOCK_BEFORE, stock(postA));
    assertEquals(STOCK_BEFORE, stock(postB));

    // Seller A confirms and ships its order. The order of seller B is not changed.
    support.sellerAction(postA.sellerToken(), orderA, CONFIRM)
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_STATUS).value(OrderStatus.SELLER_CONFIRMED.name()));
    expectStatus(buyer, orderB, OrderStatus.PLACED);
    support.shipOrder(postA.sellerToken(), orderA, SHIP_BODY)
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_STATUS).value(OrderStatus.SHIPPING.name()));
    expectStatus(buyer, orderB, OrderStatus.PLACED);
    assertEquals(POST_A_AFTER_ORDER, postGrams(postA));
    assertEquals(POST_B_AFTER_ORDER, postGrams(postB));
    assertEquals(STOCK_BEFORE, stock(postA));

    // The buyer cancels the order of seller B. Its grams go back to post B.
    support.cancelOrder(buyer.token(), orderB)
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_STATUS).value(OrderStatus.CANCELLED.name()));
    assertEquals(POST_B_AFTER_CANCEL, postGrams(postB));
    assertEquals(STOCK_BEFORE, stock(postB));
    expectStatus(buyer, orderA, OrderStatus.SHIPPING);

    // Seller A delivers, and the buyer confirms the receipt. Only the stock of seller A moves.
    support.sellerAction(postA.sellerToken(), orderA, DELIVER)
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_STATUS).value(OrderStatus.DELIVERED.name()));
    support.confirmReceipt(buyer.token(), orderA)
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_STATUS).value(OrderStatus.COMPLETED.name()));
    expectStatus(buyer, orderA, OrderStatus.COMPLETED);
    assertEquals(STOCK_A_AFTER_COMPLETE, stock(postA));
    assertEquals(STOCK_BEFORE, stock(postB));
    assertEquals(POST_A_AFTER_ORDER, postGrams(postA));
    assertEquals(POST_B_AFTER_CANCEL, postGrams(postB));
  }

  /** Reads the ID of the order that has a line on the post, from a checkout response. */
  private long orderIdOf(MvcResult checkedOut, OrderTestSupport.Post post) throws Exception {
    for (JsonNode order : api.readJson(checkedOut).get("orders")) {
      if (order.get("lines").get(0).get("listingId").asLong() == post.listingId()) {
        return order.get("id").asLong();
      }
    }
    throw new IllegalStateException("The checkout made no order for the post.");
  }

  private void expectStatus(OrderTestSupport.Buyer buyer, long orderId, OrderStatus status)
      throws Exception {
    support.getOrder(buyer.token(), orderId)
        .andExpect(jsonPath(JSON_STATUS).value(status.name()));
  }

  private long postGrams(OrderTestSupport.Post post) {
    return support.postGrams(post.listingId(), ProductCode.RAW_NEST);
  }

  private long stock(OrderTestSupport.Post post) {
    return support.stockGrams(post.sellerId(), ProductCode.RAW_NEST);
  }
}
