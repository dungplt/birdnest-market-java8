package com.birdnest.market.order.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.order.OrderTestSupport;
import com.birdnest.market.order.SellerOrderTestSupport;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.product.ProductTestSupport;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** API tests of the seller side of an order. */
class SellerOrderApiTest extends PostgresTestBase {

  private static final String LIST_PATH = "/api/seller/orders";
  private static final String ACTION_PATH = "/api/seller/orders/{id}/{action}";
  private static final String SHIP_PATH = "/api/seller/orders/{id}/ship";
  private static final String TRIP_LINK = "https://maps.example.com/trip/1";
  private static final String REVOKE_PATH = "/api/admin/users/{id}/seller/revoke";
  private static final String REVOKE_BODY = "{\"reason\":\"Test revoke\"}";
  private static final String LINK_CHAR = "a";
  private static final int LINK_OVER_MAX = 500;
  private static final long MISSING_ID = Long.MAX_VALUE;
  private static final long RAW_GRAMS_FULL = 500L;

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ListingTestSupport listings;
  private final ProductTestSupport products;
  private final SellerOrderTestSupport orders;
  private final OrderTestSupport buyerSide;

  @Autowired
  SellerOrderApiTest(MockMvc mockMvc, ApiTestSupport support, ListingTestSupport listings,
      ProductTestSupport products, SellerOrderTestSupport orders, OrderTestSupport buyerSide) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.listings = listings;
    this.products = products;
    this.orders = orders;
    this.buyerSide = buyerSide;
  }

  @Test
  void listSellerOrdersShowsOnlyOwnOrders() throws Exception {
    String token = listings.sellerWithLocation();
    long mine = orderOf(products.userId(token), OrderStatus.PLACED);
    orderOf(products.userId(listings.sellerWithLocation()), OrderStatus.PLACED);

    mockMvc.perform(get(LIST_PATH).header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].id").value(mine));
  }

  @Test
  void listSellerOrdersFiltersByStatus() throws Exception {
    String token = listings.sellerWithLocation();
    long sellerId = products.userId(token);
    orderOf(sellerId, OrderStatus.PLACED);
    long shipping = orderOf(sellerId, OrderStatus.SHIPPING);

    mockMvc.perform(get(LIST_PATH).param("status", "SHIPPING")
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].id").value(shipping))
        .andExpect(jsonPath("$.items[0].status").value("SHIPPING"));
  }

  @Test
  void listSellerOrdersWithBadStatusReturns400() throws Exception {
    String token = listings.sellerWithLocation();

    mockMvc.perform(get(LIST_PATH).param("status", "NOT_A_STATUS")
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void listSellerOrdersAsNonSellerReturns403() throws Exception {
    String token = products.newUserToken();

    mockMvc.perform(get(LIST_PATH).header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
  }

  @Test
  void listSellerOrdersWithoutTokenReturns401() throws Exception {
    mockMvc.perform(get(LIST_PATH)).andExpect(status().isUnauthorized());
  }

  @Test
  void confirmPlacedOrderReturnsSellerConfirmed() throws Exception {
    String token = listings.sellerWithLocation();
    long orderId = orderOf(products.userId(token), OrderStatus.PLACED);

    act(token, orderId, "confirm")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("SELLER_CONFIRMED"));
  }

  @Test
  void confirmOrderTwiceReturns409Ord002() throws Exception {
    String token = listings.sellerWithLocation();
    long orderId = orderOf(products.userId(token), OrderStatus.PLACED);
    act(token, orderId, "confirm").andExpect(status().isOk());

    act(token, orderId, "confirm")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ORD-002"));
  }

  @Test
  void confirmOrderOfOtherSellerReturns404() throws Exception {
    String owner = listings.sellerWithLocation();
    String other = listings.sellerWithLocation();
    long orderId = orderOf(products.userId(owner), OrderStatus.PLACED);

    act(other, orderId, "confirm")
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("ORD-001"));
  }

  @Test
  void confirmAsNonSellerReturns403() throws Exception {
    String buyer = products.newUserToken();
    long orderId = orderOf(products.userId(listings.sellerWithLocation()), OrderStatus.PLACED);

    act(buyer, orderId, "confirm")
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
    act(buyer, MISSING_ID, "confirm")
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
  }

  @Test
  void rejectPlacedOrderReturnsRejectedAndGivesGramsBack() throws Exception {
    String token = listings.sellerWithLocation();
    long sellerId = products.userId(token);
    long listingId = orders.postOf(sellerId);
    long orderId = orders.orderOn(sellerId, products.saveUser(false), listingId,
        OrderStatus.PLACED);

    act(token, orderId, "reject")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("REJECTED"));
    assertEquals(RAW_GRAMS_FULL, orders.gramsOf(listingId));
  }

  @Test
  void rejectConfirmedOrderReturns409Ord002() throws Exception {
    String token = listings.sellerWithLocation();
    long orderId = orderOf(products.userId(token), OrderStatus.SELLER_CONFIRMED);

    act(token, orderId, "reject")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ORD-002"));
  }

  @Test
  void shipConfirmedOrderStoresTripLinkAndBuyerSeesIt() throws Exception {
    String token = listings.sellerWithLocation();
    OrderTestSupport.Buyer buyer = buyerSide.newBuyer();
    long listingId = orders.postOf(products.userId(token));
    long orderId = orders.orderOn(products.userId(token), buyer.id(), listingId,
        OrderStatus.SELLER_CONFIRMED);

    ship(token, orderId, tripLinkBody(TRIP_LINK))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("SHIPPING"))
        .andExpect(jsonPath("$.tripLink").value(TRIP_LINK));
    buyerSide.getOrder(buyer.token(), orderId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tripLink").value(TRIP_LINK));
  }

  @Test
  void shipWithBadLinkReturns400() throws Exception {
    String token = listings.sellerWithLocation();
    long orderId = orderOf(products.userId(token), OrderStatus.SELLER_CONFIRMED);
    String[] badLinks = {
      "maps.example.com/trip/1",
      "ftp://maps.example.com/trip/1",
      "https://maps.example.com/trip 1",
      "https://" + String.join("", Collections.nCopies(LINK_OVER_MAX, LINK_CHAR)),
      ""
    };

    for (String link : badLinks) {
      ship(token, orderId, tripLinkBody(link))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("COM-001"));
    }
  }

  @Test
  void shipPlacedOrderReturns409Ord002() throws Exception {
    String token = listings.sellerWithLocation();
    long orderId = orderOf(products.userId(token), OrderStatus.PLACED);

    ship(token, orderId, tripLinkBody(TRIP_LINK))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ORD-002"));
  }

  @Test
  void deliverShippingOrderReturnsDelivered() throws Exception {
    String token = listings.sellerWithLocation();
    long orderId = orderOf(products.userId(token), OrderStatus.SHIPPING);

    act(token, orderId, "deliver")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("DELIVERED"));
  }

  @Test
  void deliverConfirmedOrderReturns409Ord002() throws Exception {
    String token = listings.sellerWithLocation();
    long orderId = orderOf(products.userId(token), OrderStatus.SELLER_CONFIRMED);

    act(token, orderId, "deliver")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ORD-002"));
  }

  @Test
  void revokedSellerCannotConfirmRejectOrShip() throws Exception {
    String token = listings.sellerWithLocation();
    long sellerId = products.userId(token);
    long placed = orderOf(sellerId, OrderStatus.PLACED);
    final long shipping = orderOf(sellerId, OrderStatus.SHIPPING);
    revoke(sellerId);

    act(token, placed, "confirm").andExpect(status().isForbidden());
    act(token, placed, "reject").andExpect(status().isForbidden());
    ship(token, shipping, tripLinkBody(TRIP_LINK)).andExpect(status().isForbidden());
  }

  @Test
  void revokedSellerDeliversOwnShippingOrder() throws Exception {
    String token = listings.sellerWithLocation();
    long sellerId = products.userId(token);
    long shipping = orderOf(sellerId, OrderStatus.SHIPPING);
    revoke(sellerId);

    act(token, shipping, "deliver")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(OrderStatus.DELIVERED.name()));
  }

  @Test
  void deliverAsNonSellerReturns403() throws Exception {
    long sellerId = products.userId(listings.sellerWithLocation());
    long shipping = orderOf(sellerId, OrderStatus.SHIPPING);

    act(products.newUserToken(), shipping, "deliver")
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
  }

  /** Revokes the seller with the admin token, and checks for 200. */
  private void revoke(long sellerId) throws Exception {
    mockMvc.perform(post(REVOKE_PATH, sellerId)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(products.adminToken()))
            .contentType(MediaType.APPLICATION_JSON)
            .content(REVOKE_BODY))
        .andExpect(status().isOk());
  }

  /** Makes a post of the seller and a buyer, and an order on the post with the given status. */
  private long orderOf(long sellerId, OrderStatus status) {
    long listingId = orders.postOf(sellerId);
    return orders.orderOn(sellerId, products.saveUser(false), listingId, status);
  }

  private ResultActions act(String token, long orderId, String action) throws Exception {
    return mockMvc.perform(post(ACTION_PATH, orderId, action)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token)));
  }

  private ResultActions ship(String token, long orderId, String body) throws Exception {
    return mockMvc.perform(post(SHIP_PATH, orderId)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
        .contentType(MediaType.APPLICATION_JSON)
        .content(body));
  }

  private static String tripLinkBody(String link) {
    return "{\"tripLink\":\"" + link + "\"}";
  }
}
