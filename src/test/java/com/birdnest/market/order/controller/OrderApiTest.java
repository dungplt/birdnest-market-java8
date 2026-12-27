package com.birdnest.market.order.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.order.CheckoutTestSupport;
import com.birdnest.market.order.OrderTestSupport;
import com.birdnest.market.order.OrderTestSupport.Buyer;
import com.birdnest.market.order.OrderTestSupport.Post;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.product.entity.ProductCode;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.ResultActions;

/** API tests of the buyer side of the direct orders. */
class OrderApiTest extends PostgresTestBase {

  private static final String RAW = "RAW_NEST";
  private static final String CLEANED = "CLEANED_NEST";
  private static final String FIFTY = "50";
  private static final String GRAMS_500 = "500";
  private static final String GRAMS_300 = "300";
  private static final String PHONE_GIVEN = "0901234567";
  private static final String PHONE_GIVEN_84 = "+84901234567";
  private static final String ADDRESS_GIVEN = "12 Le Loi, Ho Chi Minh";
  private static final String PROFILE_ADDRESS = "1 Test Street";
  private static final long MISSING_ID = Long.MAX_VALUE;
  private static final long RAW_TOTAL = 900000L;
  private static final long CLEANED_TOTAL = 2700000L;
  private static final long ORDER_TOTAL = 3600000L;
  private static final long RAW_PRICE = 1800000L;
  private static final long CLEANED_PRICE = 2700000L;
  private static final long RAW_POST_AFTER_ONE_ORDER = 450L;
  private static final long RAW_POST_GRAMS = 500L;
  private static final long RAW_STOCK = 1000L;
  private static final long RAW_STOCK_AFTER_COMPLETE = 950L;
  private static final int THREE_ORDERS = 3;
  private static final int PAGE_SIZE = 2;
  private static final int TOTAL_PAGES = 2;

  private static final long GRAMS_FIFTY = 50L;
  private static final long GRAMS_HUNDRED = 100L;
  private static final long GRAMS_OVER_LINE = 550L;
  private static final String CHECKOUT_EMPTY_BODY = "{}";
  private static final int TWO = 2;

  private final OrderTestSupport api;
  private final CheckoutTestSupport checkoutApi;

  @Autowired
  OrderApiTest(OrderTestSupport api, CheckoutTestSupport checkoutApi) {
    this.api = api;
    this.checkoutApi = checkoutApi;
  }

  @Test
  void listOwnOrdersReturnsNewestFirstInPages() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    long[] ids = new long[THREE_ORDERS];
    for (int i = 0; i < THREE_ORDERS; i++) {
      ids[i] = api.placeLine(buyer, post, FIFTY);
    }

    api.listOrders(buyer.token(), "?page=0&size=" + PAGE_SIZE)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", hasSize(PAGE_SIZE)))
        .andExpect(jsonPath("$.totalElements").value(THREE_ORDERS))
        .andExpect(jsonPath("$.totalPages").value(TOTAL_PAGES))
        .andExpect(jsonPath("$.items[0].id").value(ids[THREE_ORDERS - 1]))
        .andExpect(jsonPath("$.items[1].id").value(ids[THREE_ORDERS - PAGE_SIZE]));
    api.listOrders(buyer.token(), "?page=1&size=" + PAGE_SIZE)
        .andExpect(jsonPath("$.items", hasSize(1)))
        .andExpect(jsonPath("$.items[0].id").value(ids[0]));
  }

  @Test
  void listOwnOrdersFiltersByStatus() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    long first = api.placeLine(buyer, post, FIFTY);
    api.placeLine(buyer, post, FIFTY);
    api.cancelOrder(buyer.token(), first).andExpect(status().isOk());

    api.listOrders(buyer.token(), "?status=CANCELLED")
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].status").value("CANCELLED"));
    api.listOrders(buyer.token(), "?status=PLACED")
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].status").value("PLACED"));
  }

  @Test
  void listOwnOrdersWithBadStatusReturns400() throws Exception {
    Buyer buyer = api.newBuyer();

    expectError(api.listOrders(buyer.token(), "?status=NOPE"), HttpStatus.BAD_REQUEST, "COM-001");
  }

  @Test
  void listOwnOrdersWithoutTokenReturns401() throws Exception {
    api.listOrders(null, "").andExpect(status().isUnauthorized());
  }

  @Test
  void getOrderAsBuyerReturns200() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    long orderId = api.placeLine(buyer, post, FIFTY);

    api.getOrder(buyer.token(), orderId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(orderId))
        .andExpect(jsonPath("$.status").value("PLACED"))
        .andExpect(jsonPath("$.lines[0].listingId").value(post.listingId()))
        .andExpect(jsonPath("$.lines[0].listingTitle").value("Nest post"));
  }

  @Test
  void getOrderAsSellerShowsBuyerPhoneAndAddress() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    long orderId = api.placeLine(buyer, post, FIFTY);

    api.getOrder(post.sellerToken(), orderId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.phone").value(buyer.phone()))
        .andExpect(jsonPath("$.deliveryAddress").value(PROFILE_ADDRESS));
  }

  @Test
  void getOrderOfOtherUserReturns404() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    Buyer other = api.newBuyer();
    long orderId = api.placeLine(buyer, post, FIFTY);

    expectError(api.getOrder(other.token(), orderId), HttpStatus.NOT_FOUND, "ORD-001");
  }

  @Test
  void getUnknownOrderReturns404() throws Exception {
    Buyer buyer = api.newBuyer();

    expectError(api.getOrder(buyer.token(), MISSING_ID), HttpStatus.NOT_FOUND, "ORD-001");
  }

  @Test
  void cancelPlacedOrderReturnsCancelledAndGivesGramsBack() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    long orderId = api.placeLine(buyer, post, FIFTY);
    assertEquals(RAW_POST_AFTER_ONE_ORDER,
        api.postGrams(post.listingId(), ProductCode.RAW_NEST));

    api.cancelOrder(buyer.token(), orderId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CANCELLED"));
    assertEquals(RAW_POST_GRAMS,
        api.postGrams(post.listingId(), ProductCode.RAW_NEST));
  }

  @Test
  void cancelOrderAfterSellerConfirmedReturns409Ord002() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    long orderId = api.placeLine(buyer, post, FIFTY);
    api.setStatus(orderId, OrderStatus.SELLER_CONFIRMED);

    expectError(api.cancelOrder(buyer.token(), orderId), HttpStatus.CONFLICT, "ORD-002");
  }

  @Test
  void cancelOrderOfOtherBuyerReturns404() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    Buyer other = api.newBuyer();
    long orderId = api.placeLine(buyer, post, FIFTY);

    expectError(api.cancelOrder(other.token(), orderId), HttpStatus.NOT_FOUND, "ORD-001");
  }

  @Test
  void cancelWithoutTokenReturns401() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    long orderId = api.placeLine(buyer, post, FIFTY);

    api.cancelOrder(null, orderId).andExpect(status().isUnauthorized());
  }

  @Test
  void confirmReceiptOnDeliveredOrderReturnsCompleted() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    long orderId = api.placeLine(buyer, post, FIFTY);
    api.setStatus(orderId, OrderStatus.DELIVERED);

    api.confirmReceipt(buyer.token(), orderId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("COMPLETED"));
    assertEquals(RAW_STOCK_AFTER_COMPLETE,
        api.stockGrams(post.sellerId(), ProductCode.RAW_NEST));
  }

  @Test
  void confirmReceiptBeforeDeliveredReturns409Ord002() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    long orderId = api.placeLine(buyer, post, FIFTY);

    expectError(api.confirmReceipt(buyer.token(), orderId), HttpStatus.CONFLICT, "ORD-002");
    assertEquals(RAW_STOCK, api.stockGrams(post.sellerId(), ProductCode.RAW_NEST));
  }

  @Test
  void confirmReceiptByOtherUserReturns404() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    Buyer other = api.newBuyer();
    long orderId = api.placeLine(buyer, post, FIFTY);
    api.setStatus(orderId, OrderStatus.DELIVERED);

    expectError(api.confirmReceipt(other.token(), orderId), HttpStatus.NOT_FOUND, "ORD-001");
  }

  @Test
  void checkoutMakesOneOrderForEachSellerAndEmptiesTheCart() throws Exception {
    Post first = api.newPost(GRAMS_500, null);
    Post second = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    api.putCartItem(buyer, first, ProductCode.RAW_NEST, GRAMS_FIFTY);
    api.putCartItem(buyer, second, ProductCode.RAW_NEST, GRAMS_FIFTY);

    checkoutApi.checkout(buyer.token(), CHECKOUT_EMPTY_BODY)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.orders", hasSize(TWO)));

    assertEquals(0, api.cartItems(buyer.id()).size());
  }

  @Test
  void checkoutCopiesPriceAndComputesTotals() throws Exception {
    Post raw = api.newPost(GRAMS_500, null);
    Post cleaned = api.newPostOfSeller(raw, null, GRAMS_300);
    Buyer buyer = api.newBuyer();
    api.putCartItem(buyer, raw, ProductCode.RAW_NEST, GRAMS_FIFTY);
    api.putCartItem(buyer, cleaned, ProductCode.CLEANED_NEST, GRAMS_HUNDRED);

    checkoutApi.checkout(buyer.token(), CHECKOUT_EMPTY_BODY)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.orders[0].lines[0].productCode").value(RAW))
        .andExpect(jsonPath("$.orders[0].lines[0].pricePer100g").value(RAW_PRICE))
        .andExpect(jsonPath("$.orders[0].lines[0].lineTotal").value(RAW_TOTAL))
        .andExpect(jsonPath("$.orders[0].lines[1].productCode").value(CLEANED))
        .andExpect(jsonPath("$.orders[0].lines[1].pricePer100g").value(CLEANED_PRICE))
        .andExpect(jsonPath("$.orders[0].lines[1].lineTotal").value(CLEANED_TOTAL))
        .andExpect(jsonPath("$.orders[0].totalAmount").value(ORDER_TOTAL));
  }

  @Test
  void checkoutCutsPostLineGrams() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    api.putCartItem(buyer, post, ProductCode.RAW_NEST, GRAMS_FIFTY);

    checkoutApi.checkout(buyer.token(), CHECKOUT_EMPTY_BODY)
        .andExpect(status().isCreated());

    assertEquals(RAW_POST_AFTER_ONE_ORDER,
        api.postGrams(post.listingId(), ProductCode.RAW_NEST));
  }

  @Test
  void checkoutKeepsAddOnChoiceOfEachLine() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    api.putCartItem(buyer, post.listingId(), ProductCode.RAW_NEST, GRAMS_FIFTY, false, true);

    checkoutApi.checkout(buyer.token(), CHECKOUT_EMPTY_BODY)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.orders[0].lines[0].sugar").value(false))
        .andExpect(jsonPath("$.orders[0].lines[0].driedApple").value(true));
  }

  @Test
  void checkoutWithAddOnsOffHasSameTotal() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    api.putCartItem(buyer, post.listingId(), ProductCode.RAW_NEST, GRAMS_FIFTY, false, false);

    checkoutApi.checkout(buyer.token(), CHECKOUT_EMPTY_BODY)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.orders[0].lines[0].lineTotal").value(RAW_TOTAL))
        .andExpect(jsonPath("$.orders[0].totalAmount").value(RAW_TOTAL));
  }

  @Test
  void checkoutUsesProfileAddressAndPhoneWhenMissing() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    api.putCartItem(buyer, post, ProductCode.RAW_NEST, GRAMS_FIFTY);

    checkoutApi.checkout(buyer.token(), CHECKOUT_EMPTY_BODY)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.orders[0].deliveryAddress").value(PROFILE_ADDRESS))
        .andExpect(jsonPath("$.orders[0].phone").value(buyer.phone()));
  }

  @Test
  void checkoutUsesGivenAddressAndPhone() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    api.putCartItem(buyer, post, ProductCode.RAW_NEST, GRAMS_FIFTY);
    String body = "{\"deliveryAddress\":\"" + ADDRESS_GIVEN + "\",\"phone\":\"" + PHONE_GIVEN
        + "\"}";

    checkoutApi.checkout(buyer.token(), body)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.orders[0].deliveryAddress").value(ADDRESS_GIVEN))
        .andExpect(jsonPath("$.orders[0].phone").value(PHONE_GIVEN_84));
  }

  @Test
  void checkoutDefaultsToCod() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    api.putCartItem(buyer, post, ProductCode.RAW_NEST, GRAMS_FIFTY);

    checkoutApi.checkout(buyer.token(), CHECKOUT_EMPTY_BODY)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.orders[0].paymentMethod").value("COD"));
  }

  @Test
  void checkoutWithOrderOfTwoPostsOfOneSellerHasTwoLines() throws Exception {
    List<Post> posts = api.newSellerWithTwoPosts(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    api.putCartItem(buyer, posts.get(0), ProductCode.RAW_NEST, GRAMS_FIFTY);
    api.putCartItem(buyer, posts.get(1), ProductCode.RAW_NEST, GRAMS_FIFTY);

    checkoutApi.checkout(buyer.token(), CHECKOUT_EMPTY_BODY)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.orders", hasSize(1)))
        .andExpect(jsonPath("$.orders[0].lines", hasSize(TWO)));
  }

  @Test
  void checkoutWithOnlinePaymentReturns400Ord005AndChangesNothing() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    api.putCartItem(buyer, post, ProductCode.RAW_NEST, GRAMS_FIFTY);

    expectError(checkoutApi.checkout(buyer.token(), "{\"paymentMethod\":\"ONLINE\"}"),
        HttpStatus.BAD_REQUEST, "ORD-005");

    assertEquals(1, api.cartItems(buyer.id()).size());
    assertEquals(RAW_POST_GRAMS, api.postGrams(post.listingId(), ProductCode.RAW_NEST));
  }

  @Test
  void checkoutWithEmptyCartReturns409Ord006() throws Exception {
    api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();

    expectError(checkoutApi.checkout(buyer.token(), CHECKOUT_EMPTY_BODY),
        HttpStatus.CONFLICT, "ORD-006");
  }

  @Test
  void checkoutWithBadPhoneReturns400() throws Exception {
    Buyer buyer = api.newBuyer();

    expectError(checkoutApi.checkout(buyer.token(), "{\"phone\":\"123\"}"),
        HttpStatus.BAD_REQUEST, "COM-001");
  }

  @Test
  void checkoutWithBlankAddressReturns400() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    api.putCartItem(buyer, post, ProductCode.RAW_NEST, GRAMS_FIFTY);

    expectError(checkoutApi.checkout(buyer.token(), "{\"deliveryAddress\":\"\"}"),
        HttpStatus.BAD_REQUEST, "COM-001");
  }

  @Test
  void checkoutWithNoAddressAnywhereReturns400() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    api.putCartItem(buyer, post, ProductCode.RAW_NEST, GRAMS_FIFTY);
    api.blankDefaultAddress(buyer.id());

    expectError(checkoutApi.checkout(buyer.token(), CHECKOUT_EMPTY_BODY),
        HttpStatus.BAD_REQUEST, "COM-001");
  }

  @Test
  void checkoutWithoutTokenReturns401() throws Exception {
    checkoutApi.checkout(null, CHECKOUT_EMPTY_BODY)
        .andExpect(status().isUnauthorized());
  }

  @Test
  void checkoutWithPostSwitchedOffReturns404AndChangesNothing() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    api.putCartItem(buyer, post, ProductCode.RAW_NEST, GRAMS_FIFTY);
    api.setActive(post.sellerToken(), post.listingId(), false)
        .andExpect(status().isOk());

    expectError(checkoutApi.checkout(buyer.token(), CHECKOUT_EMPTY_BODY),
        HttpStatus.NOT_FOUND, "LST-001");

    assertEquals(1, api.cartItems(buyer.id()).size());
    assertEquals(RAW_POST_GRAMS, api.postGrams(post.listingId(), ProductCode.RAW_NEST));
  }

  @Test
  void checkoutWithItemAboveLineQuantityReturns409Ord003AndChangesNothing() throws Exception {
    Post first = api.newPost(GRAMS_500, null);
    Post second = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    api.putCartItem(buyer, first, ProductCode.RAW_NEST, GRAMS_FIFTY);
    api.putCartItem(buyer, second, ProductCode.RAW_NEST, GRAMS_OVER_LINE);

    expectError(checkoutApi.checkout(buyer.token(), CHECKOUT_EMPTY_BODY),
        HttpStatus.CONFLICT, "ORD-003");
    checkoutApi.checkout(buyer.token(), CHECKOUT_EMPTY_BODY)
        .andExpect(jsonPath("$.message")
            .value("Not enough quantity on the post. Only 500 g left."));

    assertEquals(RAW_POST_GRAMS, api.postGrams(first.listingId(), ProductCode.RAW_NEST));
    assertEquals(TWO, api.cartItems(buyer.id()).size());
    api.listOrders(buyer.token(), "")
        .andExpect(jsonPath("$.totalElements").value(0));
  }

  @Test
  void checkoutWithOwnPostReturns409Ord004() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer seller = api.sellerAsBuyer(post);
    api.putCartItem(seller, post, ProductCode.RAW_NEST, GRAMS_FIFTY);

    expectError(checkoutApi.checkout(seller.token(), CHECKOUT_EMPTY_BODY),
        HttpStatus.CONFLICT, "ORD-004");
  }

  /** Checks the status and the error code of an error response. */
  private static void expectError(ResultActions result, HttpStatus httpStatus, String code)
      throws Exception {
    result.andExpect(status().is(httpStatus.value()))
        .andExpect(jsonPath("$.code").value(code));
  }
}
