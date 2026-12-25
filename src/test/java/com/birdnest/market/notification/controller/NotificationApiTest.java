package com.birdnest.market.notification.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.order.SellerOrderTestSupport;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.product.ProductTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** API tests of the notifications of a user (CR-5, revision 4). */
class NotificationApiTest extends PostgresTestBase {

  private static final String NOTIFICATIONS_PATH = "/api/notifications";
  private static final String REVOKE_PATH = "/api/admin/users/{id}/seller/revoke";
  private static final String REVOKE_BODY = "{\"reason\":\"Test revoke\"}";
  private static final String TYPE_REVOKED = "SELLER_REVOKED";
  private static final String TYPE_DELIVER_ORDER = "SELLER_REVOKED_DELIVER_ORDER";
  private static final String PAGE = "page";
  private static final String SIZE = "size";
  private static final String PAGE_SIZE_TWO = "2";
  private static final int ROWS_OF_SELLER = 3;
  private static final int PAGES_OF_SELLER = 2;
  private static final String PAGE_ONE = "1";
  private static final String BAD_PAGE = "-1";
  private static final String CODE_COM_001 = "COM-001";

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ListingTestSupport listings;
  private final ProductTestSupport products;
  private final SellerOrderTestSupport orders;

  @Autowired
  NotificationApiTest(MockMvc mockMvc, ApiTestSupport support, ListingTestSupport listings,
      ProductTestSupport products, SellerOrderTestSupport orders) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.listings = listings;
    this.products = products;
    this.orders = orders;
  }

  @Test
  void listShowsOnlyOwnNewestFirstInPages() throws Exception {
    String sellerToken = listings.sellerWithLocation();
    long sellerId = products.userId(sellerToken);
    orders.orderOn(sellerId, products.saveUser(false), orders.postOf(sellerId),
        OrderStatus.SHIPPING);
    orders.orderOn(sellerId, products.saveUser(false), orders.postOf(sellerId),
        OrderStatus.SHIPPING);
    revoke(sellerId);
    String otherToken = listings.sellerWithLocation();

    // One SELLER_REVOKED row, then one SELLER_REVOKED_DELIVER_ORDER row for each shipping order.
    // The newest row is the last delivery row. The oldest row is on the second page.
    mockMvc.perform(get(NOTIFICATIONS_PATH).param(SIZE, PAGE_SIZE_TWO)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(sellerToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(ROWS_OF_SELLER))
        .andExpect(jsonPath("$.totalPages").value(PAGES_OF_SELLER))
        .andExpect(jsonPath("$.items[0].type").value(TYPE_DELIVER_ORDER))
        .andExpect(jsonPath("$.items[0].orderId").isNumber());
    mockMvc.perform(get(NOTIFICATIONS_PATH).param(PAGE, PAGE_ONE).param(SIZE, PAGE_SIZE_TWO)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(sellerToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(1))
        .andExpect(jsonPath("$.items[0].type").value(TYPE_REVOKED))
        .andExpect(jsonPath("$.items[0].orderId").doesNotExist());
    mockMvc.perform(get(NOTIFICATIONS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(otherToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(0));
  }

  @Test
  void listWithBadPageReturns400() throws Exception {
    String token = products.newUserToken();

    mockMvc.perform(get(NOTIFICATIONS_PATH).param(PAGE, BAD_PAGE)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(CODE_COM_001));
  }

  @Test
  void listWithoutTokenReturns401() throws Exception {
    mockMvc.perform(get(NOTIFICATIONS_PATH))
        .andExpect(status().isUnauthorized());
  }

  private void revoke(long sellerId) throws Exception {
    mockMvc.perform(post(REVOKE_PATH, sellerId)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(products.adminToken()))
            .contentType(MediaType.APPLICATION_JSON)
            .content(REVOKE_BODY))
        .andExpect(status().isOk());
  }
}
