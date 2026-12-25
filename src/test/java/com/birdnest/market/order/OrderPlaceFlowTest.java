package com.birdnest.market.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.product.entity.ProductCode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Flow 1 of CR-5 (place and complete, the happy path). A buyer orders 300 g from a post of 500 g.
 * The seller confirms, ships, and delivers. The buyer confirms the receipt. The seller stock
 * changes only at COMPLETED.
 */
class OrderPlaceFlowTest extends PostgresTestBase {

  private static final String POST_GRAMS = "500";
  private static final String ORDER_GRAMS = "300";
  private static final long LEFT_ON_POST = 200L;
  private static final long STOCK_BEFORE = 1000L;
  private static final long STOCK_AFTER = 700L;
  private static final String TRIP_LINK = "https://maps.example.com/trip/42";
  private static final String SHIP_BODY = "{\"tripLink\":\"" + TRIP_LINK + "\"}";
  private static final String JSON_STATUS = "$.status";
  private static final String JSON_TRIP_LINK = "$.tripLink";
  private static final String CONFIRM = "confirm";
  private static final String DELIVER = "deliver";

  private final OrderTestSupport support;

  @Autowired
  OrderPlaceFlowTest(OrderTestSupport support) {
    this.support = support;
  }

  @Test
  void orderGoesFromPlacedToCompletedAndStockChangesOnlyAtCompleted() throws Exception {
    OrderTestSupport.Post post = support.newPost(POST_GRAMS, null);
    OrderTestSupport.Buyer buyer = support.newBuyer();
    long orderId = support.placeLine(buyer, post, ORDER_GRAMS);
    assertState(buyer.token(), post, orderId, OrderStatus.PLACED, STOCK_BEFORE);

    support.sellerAction(post.sellerToken(), orderId, CONFIRM)
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_STATUS).value(OrderStatus.SELLER_CONFIRMED.name()));
    assertState(buyer.token(), post, orderId, OrderStatus.SELLER_CONFIRMED, STOCK_BEFORE);

    support.shipOrder(post.sellerToken(), orderId, SHIP_BODY)
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_STATUS).value(OrderStatus.SHIPPING.name()));
    assertState(buyer.token(), post, orderId, OrderStatus.SHIPPING, STOCK_BEFORE);
    // The buyer sees the trip link after the seller ships.
    support.getOrder(buyer.token(), orderId)
        .andExpect(jsonPath(JSON_TRIP_LINK).value(TRIP_LINK));

    support.sellerAction(post.sellerToken(), orderId, DELIVER)
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_STATUS).value(OrderStatus.DELIVERED.name()));
    assertState(buyer.token(), post, orderId, OrderStatus.DELIVERED, STOCK_BEFORE);

    support.confirmReceipt(buyer.token(), orderId)
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_STATUS).value(OrderStatus.COMPLETED.name()));
    assertState(buyer.token(), post, orderId, OrderStatus.COMPLETED, STOCK_AFTER);
  }

  /** Checks the status of the order, the grams on the post line, and the seller stock. */
  private void assertState(String buyerToken, OrderTestSupport.Post post, long orderId,
      OrderStatus expected, long stock) throws Exception {
    support.getOrder(buyerToken, orderId)
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_STATUS).value(expected.name()));
    assertEquals(LEFT_ON_POST, support.postGrams(post.listingId(), ProductCode.RAW_NEST));
    assertEquals(stock, support.stockGrams(post.sellerId(), ProductCode.RAW_NEST));
  }
}
