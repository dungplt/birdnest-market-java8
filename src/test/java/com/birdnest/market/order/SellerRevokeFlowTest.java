package com.birdnest.market.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.product.ProductTestSupport;
import com.birdnest.market.product.entity.ProductCode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Flow 4 of CR-5 (seller revoked). One post has four orders, one in each state: PLACED,
 * SELLER_CONFIRMED, SHIPPING, and DELIVERED. Then the admin revokes the seller.
 */
class SellerRevokeFlowTest extends PostgresTestBase {

  private static final String POST_GRAMS = "1000";
  private static final int SELLER_ROWS = 2;
  private static final String ORDER_GRAMS = "100";
  private static final long POST_AFTER_ORDERS = 600L;
  private static final long POST_AFTER_REVOKE = 800L;
  private static final String REVOKE_PATH = "/api/admin/users/{id}/seller/revoke";
  private static final String REVOKE_BODY = "{\"reason\":\"Breaks the rules\"}";
  private static final String NOTIFICATIONS_PATH = "/api/notifications";
  private static final String CONFIRM = "confirm";
  private static final String DELIVER = "deliver";
  private static final String TRIP_BODY = "{\"tripLink\":\"https://example.com/trip\"}";
  private static final String TYPE_CANCELLED = "ORDER_CANCELLED_SELLER_REVOKED";
  private static final String TYPE_SHIPPING = "ORDER_SHIPPING_SELLER_REVOKED";
  private static final String TYPE_REVOKED = "SELLER_REVOKED";
  private static final String TYPE_DELIVER_ORDER = "SELLER_REVOKED_DELIVER_ORDER";

  private final MockMvc mockMvc;
  private final ApiTestSupport api;
  private final ProductTestSupport products;
  private final OrderTestSupport orders;

  @Autowired
  SellerRevokeFlowTest(MockMvc mockMvc, ApiTestSupport api, ProductTestSupport products,
      OrderTestSupport orders) {
    this.mockMvc = mockMvc;
    this.api = api;
    this.products = products;
    this.orders = orders;
  }

  @Test
  void revokeCancelsOpenOrdersAndNotifiesBuyersAndSeller() throws Exception {
    OrderTestSupport.Post post = orders.newPost(POST_GRAMS, null);
    OrderTestSupport.Buyer confirmedBuyer = orders.newBuyer();
    long confirmed = orders.placeLine(confirmedBuyer, post, ORDER_GRAMS);
    orders.sellerAction(post.sellerToken(), confirmed, CONFIRM).andExpect(status().isOk());
    OrderTestSupport.Buyer shippingBuyer = orders.newBuyer();
    long shipping = orders.placeLine(shippingBuyer, post, ORDER_GRAMS);
    orders.sellerAction(post.sellerToken(), shipping, CONFIRM).andExpect(status().isOk());
    orders.shipOrder(post.sellerToken(), shipping, TRIP_BODY).andExpect(status().isOk());
    OrderTestSupport.Buyer deliveredBuyer = orders.newBuyer();
    long delivered = orders.placeLine(deliveredBuyer, post, ORDER_GRAMS);
    orders.sellerAction(post.sellerToken(), delivered, CONFIRM).andExpect(status().isOk());
    orders.shipOrder(post.sellerToken(), delivered, TRIP_BODY).andExpect(status().isOk());
    orders.sellerAction(post.sellerToken(), delivered, DELIVER).andExpect(status().isOk());
    OrderTestSupport.Buyer placedBuyer = orders.newBuyer();
    final long placed = orders.placeLine(placedBuyer, post, ORDER_GRAMS);
    assertEquals(POST_AFTER_ORDERS, orders.postGrams(post.listingId(), ProductCode.RAW_NEST));

    revoke(post.sellerId());

    // Each status after the revoke. Only the open PLACED and SELLER_CONFIRMED orders change.
    assertStatus(placedBuyer, placed, OrderStatus.CANCELLED);
    assertStatus(confirmedBuyer, confirmed, OrderStatus.CANCELLED);
    assertStatus(shippingBuyer, shipping, OrderStatus.SHIPPING);
    assertStatus(deliveredBuyer, delivered, OrderStatus.DELIVERED);
    assertEquals(POST_AFTER_REVOKE, orders.postGrams(post.listingId(), ProductCode.RAW_NEST));

    // Buyers of the changed orders and the seller get notifications. The delivered buyer none.
    notificationsOf(placedBuyer.token())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].type").value(TYPE_CANCELLED))
        .andExpect(jsonPath("$.items[0].orderId").value(placed));
    notificationsOf(confirmedBuyer.token())
        .andExpect(jsonPath("$.items[0].type").value(TYPE_CANCELLED))
        .andExpect(jsonPath("$.items[0].orderId").value(confirmed));
    notificationsOf(shippingBuyer.token())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].type").value(TYPE_SHIPPING))
        .andExpect(jsonPath("$.items[0].orderId").value(shipping));
    notificationsOf(deliveredBuyer.token())
        .andExpect(jsonPath("$.totalElements").value(0));
    notificationsOf(post.sellerToken())
        .andExpect(jsonPath("$.totalElements").value(SELLER_ROWS))
        .andExpect(jsonPath("$.items[0].type").value(TYPE_DELIVER_ORDER))
        .andExpect(jsonPath("$.items[0].orderId").value(shipping))
        .andExpect(jsonPath("$.items[1].type").value(TYPE_REVOKED))
        .andExpect(jsonPath("$.items[1].orderId").doesNotExist());

    // The revoked seller delivers its shipping order. The buyer then confirms the receipt.
    orders.sellerAction(post.sellerToken(), shipping, DELIVER)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(OrderStatus.DELIVERED.name()));
    orders.confirmReceipt(shippingBuyer.token(), shipping)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(OrderStatus.COMPLETED.name()));
  }

  private void assertStatus(OrderTestSupport.Buyer buyer, long orderId, OrderStatus status)
      throws Exception {
    orders.getOrder(buyer.token(), orderId)
        .andExpect(jsonPath("$.status").value(status.name()));
  }

  private void revoke(long sellerId) throws Exception {
    mockMvc.perform(post(REVOKE_PATH, sellerId)
            .header(HttpHeaders.AUTHORIZATION, api.bearer(products.adminToken()))
            .contentType(MediaType.APPLICATION_JSON)
            .content(REVOKE_BODY))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.seller").value(false));
  }

  private ResultActions notificationsOf(String token)
      throws Exception {
    return mockMvc.perform(get(NOTIFICATIONS_PATH)
            .header(HttpHeaders.AUTHORIZATION, api.bearer(token)))
        .andExpect(status().isOk());
  }
}
