package com.birdnest.market.order.controller;

import static com.birdnest.market.order.CartTestSupport.itemBody;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.order.CartTestSupport;
import com.birdnest.market.order.OrderTestSupport;
import com.birdnest.market.order.OrderTestSupport.Buyer;
import com.birdnest.market.order.OrderTestSupport.Post;
import com.birdnest.market.product.entity.ProductCode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.ResultActions;

/** API tests of the cart of the buyer. */
class CartApiTest extends PostgresTestBase {

  private static final String RAW = "RAW_NEST";
  private static final String CLEANED = "CLEANED_NEST";
  private static final String TOO_LONG_CODE =
      "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA";
  private static final String UNKNOWN_CODE = "NOT_A_PRODUCT";
  private static final String POST_STOCK_FIVE_HUNDRED = "500";
  private static final String POST_STOCK_THREE_HUNDRED = "300";
  private static final String BAD_UNIT_BODY = "{\"listingId\":%d,\"productCode\":\"RAW_NEST\","
      + "\"quantity\":{\"amount\":50,\"unit\":\"POUND\"}}";
  private static final String NO_FLAGS = "";
  private static final String ADD_ONS_OFF = ",\"sugar\":false,\"driedApple\":false";
  private static final String SELLER_NAME = "Nest Shop";
  private static final String POST_TITLE = "Nest post";
  private static final long GRAMS_FIFTY = 50L;
  private static final long GRAMS_ONE_TWENTY = 120L;
  private static final long GRAMS_ZERO = 0L;
  private static final long GRAMS_THREE_HUNDRED = 300L;
  private static final long GRAMS_FIVE_HUNDRED = 500L;
  private static final long GRAMS_FIVE_FIFTY = 550L;
  private static final long MISSING_ID = Long.MAX_VALUE;
  private static final long RAW_PRICE = 1800000L;
  private static final long LIVE_PRICE = 2000000L;
  private static final long RAW_TOTAL_FIFTY = 900000L;
  private static final long LIVE_TOTAL_FIFTY = 1000000L;
  private static final long RAW_TOTAL_FIVE_HUNDRED = 9000000L;
  private static final long RAW_TOTAL_TWO_ITEMS = 1800000L;
  private static final int TWO_ITEMS = 2;

  private final OrderTestSupport api;
  private final CartTestSupport cart;

  @Autowired
  CartApiTest(OrderTestSupport api, CartTestSupport cart) {
    this.api = api;
    this.cart = cart;
  }

  @Test
  void getCartOfNewUserIsEmpty() throws Exception {
    Buyer buyer = api.newBuyer();

    cart.getCart(buyer.token())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", hasSize(0)))
        .andExpect(jsonPath("$.totalAmount").value(0));
  }

  @Test
  void getCartShowsLivePriceAndTotal() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();
    cart.putItem(buyer.token(), itemBody(post.listingId(), RAW, GRAMS_FIFTY, NO_FLAGS))
        .andExpect(status().isOk());
    cart.setLinePrice(post.listingId(), ProductCode.RAW_NEST, LIVE_PRICE);

    cart.getCart(buyer.token())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].listingId").value(post.listingId()))
        .andExpect(jsonPath("$.items[0].listingTitle").value(POST_TITLE))
        .andExpect(jsonPath("$.items[0].seller.name").value(SELLER_NAME))
        .andExpect(jsonPath("$.items[0].productCode").value(RAW))
        .andExpect(jsonPath("$.items[0].pricePer100g").value(LIVE_PRICE))
        .andExpect(jsonPath("$.items[0].quantity.grams").value(GRAMS_FIFTY))
        .andExpect(jsonPath("$.items[0].lineTotal").value(LIVE_TOTAL_FIFTY))
        .andExpect(jsonPath("$.items[0].available").value(true))
        .andExpect(jsonPath("$.items[0].availableQuantity").value(GRAMS_FIVE_HUNDRED))
        .andExpect(jsonPath("$.totalAmount").value(LIVE_TOTAL_FIFTY));
  }

  @Test
  void getCartMarksItemNotAvailableWhenPostSwitchedOff() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();
    cart.putItem(buyer.token(), itemBody(post.listingId(), RAW, GRAMS_FIFTY, NO_FLAGS))
        .andExpect(status().isOk());
    api.setActive(post.sellerToken(), post.listingId(), false).andExpect(status().isOk());

    cart.getCart(buyer.token())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].available").value(false))
        .andExpect(jsonPath("$.items[0].pricePer100g").value(0))
        .andExpect(jsonPath("$.items[0].lineTotal").value(0))
        .andExpect(jsonPath("$.items[0].availableQuantity").value(0))
        .andExpect(jsonPath("$.items[0].seller.name").value(SELLER_NAME))
        .andExpect(jsonPath("$.totalAmount").value(0));
  }

  @Test
  void getCartMarksItemNotAvailableWhenLineHasFewerGrams() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();
    cart.putItem(buyer.token(),
        itemBody(post.listingId(), RAW, GRAMS_FIVE_HUNDRED, NO_FLAGS))
        .andExpect(status().isOk());
    cart.setLineGrams(post.listingId(), ProductCode.RAW_NEST, GRAMS_THREE_HUNDRED);

    cart.getCart(buyer.token())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].available").value(false))
        .andExpect(jsonPath("$.items[0].pricePer100g").value(RAW_PRICE))
        .andExpect(jsonPath("$.items[0].lineTotal").value(RAW_TOTAL_FIVE_HUNDRED))
        .andExpect(jsonPath("$.items[0].availableQuantity").value(GRAMS_THREE_HUNDRED))
        .andExpect(jsonPath("$.totalAmount").value(RAW_TOTAL_FIVE_HUNDRED));
  }

  @Test
  void getCartWithoutTokenReturns401() throws Exception {
    cart.getCart(null).andExpect(status().isUnauthorized());
  }

  @Test
  void putItemAddsItemWithAddOnsOnByDefault() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();

    cart.putItem(buyer.token(), itemBody(post.listingId(), RAW, GRAMS_FIFTY, NO_FLAGS))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", hasSize(1)))
        .andExpect(jsonPath("$.items[0].sugar").value(true))
        .andExpect(jsonPath("$.items[0].driedApple").value(true))
        .andExpect(jsonPath("$.totalAmount").value(RAW_TOTAL_FIFTY));
  }

  @Test
  void putItemWithAddOnsOffKeepsTotalSame() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();

    cart.putItem(buyer.token(), itemBody(post.listingId(), RAW, GRAMS_FIFTY, ADD_ONS_OFF))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].sugar").value(false))
        .andExpect(jsonPath("$.items[0].driedApple").value(false))
        .andExpect(jsonPath("$.totalAmount").value(RAW_TOTAL_FIFTY));
  }

  @Test
  void putItemTwiceReplacesTheItem() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();
    cart.putItem(buyer.token(), itemBody(post.listingId(), RAW, GRAMS_FIFTY, NO_FLAGS))
        .andExpect(status().isOk());

    cart.putItem(buyer.token(),
        itemBody(post.listingId(), RAW, GRAMS_THREE_HUNDRED, ADD_ONS_OFF))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", hasSize(1)))
        .andExpect(jsonPath("$.items[0].quantity.grams").value(GRAMS_THREE_HUNDRED))
        .andExpect(jsonPath("$.items[0].sugar").value(false));
  }

  @Test
  void putItemKeepsItemsOfTwoSellers() throws Exception {
    Post first = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Post second = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();
    cart.putItem(buyer.token(), itemBody(first.listingId(), RAW, GRAMS_FIFTY, NO_FLAGS))
        .andExpect(status().isOk());

    cart.putItem(buyer.token(), itemBody(second.listingId(), RAW, GRAMS_FIFTY, NO_FLAGS))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", hasSize(TWO_ITEMS)))
        .andExpect(jsonPath("$.totalAmount").value(RAW_TOTAL_TWO_ITEMS));
  }

  @Test
  void putItemWithGramsNotInStepOf50Returns400Prd003() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();

    expectError(cart.putItem(buyer.token(),
            itemBody(post.listingId(), RAW, GRAMS_ONE_TWENTY, NO_FLAGS)),
        HttpStatus.BAD_REQUEST, "PRD-003");
  }

  @Test
  void putItemWithZeroGramsReturns400() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();

    expectError(cart.putItem(buyer.token(), itemBody(post.listingId(), RAW, GRAMS_ZERO,
            NO_FLAGS)),
        HttpStatus.BAD_REQUEST, "PRD-003");
  }

  @Test
  void putItemAboveLineQuantityReturns409Ord003() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();

    expectError(cart.putItem(buyer.token(),
            itemBody(post.listingId(), RAW, GRAMS_FIVE_FIFTY, NO_FLAGS)),
        HttpStatus.CONFLICT, "ORD-003");

    cart.putItem(buyer.token(), itemBody(post.listingId(), RAW, GRAMS_FIVE_FIFTY, NO_FLAGS))
        .andExpect(jsonPath("$.message")
            .value("Not enough quantity on the post. Only 500 g left."));
  }

  @Test
  void putItemAtExactLineQuantityReturns200() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();

    cart.putItem(buyer.token(),
            itemBody(post.listingId(), RAW, GRAMS_FIVE_HUNDRED, NO_FLAGS))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].available").value(true));
  }

  @Test
  void putItemOnOwnPostReturns409Ord004() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer seller = api.sellerAsBuyer(post);

    expectError(cart.putItem(seller.token(),
            itemBody(post.listingId(), RAW, GRAMS_FIFTY, NO_FLAGS)),
        HttpStatus.CONFLICT, "ORD-004");
  }

  @Test
  void putItemOnUnknownPostReturns404() throws Exception {
    Buyer buyer = api.newBuyer();

    expectError(cart.putItem(buyer.token(), itemBody(MISSING_ID, RAW, GRAMS_FIFTY, NO_FLAGS)),
        HttpStatus.NOT_FOUND, "LST-001");
  }

  @Test
  void putItemOnSwitchedOffPostReturns404() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();
    api.setActive(post.sellerToken(), post.listingId(), false).andExpect(status().isOk());

    expectError(cart.putItem(buyer.token(),
            itemBody(post.listingId(), RAW, GRAMS_FIFTY, NO_FLAGS)),
        HttpStatus.NOT_FOUND, "LST-001");
  }

  @Test
  void putItemOnPostOfLockedSellerReturns404() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();
    api.lockSeller(post.sellerId());

    expectError(cart.putItem(buyer.token(),
            itemBody(post.listingId(), RAW, GRAMS_FIFTY, NO_FLAGS)),
        HttpStatus.NOT_FOUND, "LST-001");
  }

  @Test
  void putItemWithTypeNotOnPostReturns400() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();

    expectError(cart.putItem(buyer.token(),
            itemBody(post.listingId(), CLEANED, GRAMS_FIFTY, NO_FLAGS)),
        HttpStatus.BAD_REQUEST, "COM-001");
  }

  @Test
  void putItemWithUnknownProductCodeReturns404Prd001() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();

    expectError(cart.putItem(buyer.token(),
            itemBody(post.listingId(), UNKNOWN_CODE, GRAMS_FIFTY, NO_FLAGS)),
        HttpStatus.NOT_FOUND, "PRD-001");
  }

  @Test
  void putItemWithUnknownUnitReturns400() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();
    String body = String.format(BAD_UNIT_BODY, post.listingId());

    cart.putItem(buyer.token(), body).andExpect(status().isBadRequest());
  }

  @Test
  void putItemWithoutTokenReturns401() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);

    cart.putItem(null, itemBody(post.listingId(), RAW, GRAMS_FIFTY, NO_FLAGS))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void deleteItemRemovesItem() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();
    cart.putItem(buyer.token(), itemBody(post.listingId(), RAW, GRAMS_FIFTY, NO_FLAGS))
        .andExpect(status().isOk());

    cart.removeItem(buyer.token(), post.listingId(), RAW)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", hasSize(0)))
        .andExpect(jsonPath("$.totalAmount").value(0));
  }

  @Test
  void deleteItemNotInCartReturns200() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();

    cart.removeItem(buyer.token(), post.listingId(), RAW)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", hasSize(0)));
  }

  @Test
  void deleteItemWithTooLongProductCodeReturns400() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();

    expectError(cart.removeItem(buyer.token(), post.listingId(), TOO_LONG_CODE),
        HttpStatus.BAD_REQUEST, "COM-001");
  }

  @Test
  void deleteItemWithUnknownProductCodeReturns404() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Buyer buyer = api.newBuyer();

    expectError(cart.removeItem(buyer.token(), post.listingId(), UNKNOWN_CODE),
        HttpStatus.NOT_FOUND, "PRD-001");
  }

  @Test
  void deleteCartEmptiesTheCart() throws Exception {
    Post post = api.newPost(POST_STOCK_FIVE_HUNDRED, null);
    Post cleaned = api.newPostOfSeller(post, null, POST_STOCK_THREE_HUNDRED);
    Buyer buyer = api.newBuyer();
    cart.putItem(buyer.token(), itemBody(post.listingId(), RAW, GRAMS_FIFTY, NO_FLAGS))
        .andExpect(status().isOk());
    cart.putItem(buyer.token(), itemBody(cleaned.listingId(), CLEANED, GRAMS_FIFTY, NO_FLAGS))
        .andExpect(status().isOk());

    cart.clearCart(buyer.token())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", hasSize(0)))
        .andExpect(jsonPath("$.totalAmount").value(0));
  }

  @Test
  void deleteCartWithoutTokenReturns401() throws Exception {
    cart.clearCart(null).andExpect(status().isUnauthorized());
  }

  private static void expectError(ResultActions result, HttpStatus httpStatus, String code)
      throws Exception {
    result.andExpect(status().is(httpStatus.value()))
        .andExpect(jsonPath("$.code").value(code));
  }
}
