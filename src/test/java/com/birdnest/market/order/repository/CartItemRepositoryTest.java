package com.birdnest.market.order.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.order.OrderTestSupport;
import com.birdnest.market.order.OrderTestSupport.Buyer;
import com.birdnest.market.order.OrderTestSupport.Post;
import com.birdnest.market.order.entity.CartItem;
import com.birdnest.market.product.entity.ProductCode;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Tests the cart item mapping and the seller query of a cart, against the database. */
class CartItemRepositoryTest extends PostgresTestBase {

  private static final String GRAMS_500 = "500";
  private static final long FIFTY = 50L;
  private static final long HUNDRED = 100L;
  private static final int SELLER_COUNT = 2;

  private final OrderTestSupport api;
  private final CartItemRepository cartItems;

  @Autowired
  CartItemRepositoryTest(OrderTestSupport api, CartItemRepository cartItems) {
    this.api = api;
    this.cartItems = cartItems;
  }

  @Test
  void cartItemKeepsPostProductGramsAndAddOns() throws Exception {
    Post post = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();

    api.putCartItem(buyer, post.listingId(), ProductCode.RAW_NEST, HUNDRED, false, true);

    List<CartItem> items = api.cartItems(buyer.id());
    assertEquals(1, items.size());
    CartItem item = items.get(0);
    assertEquals(post.listingId(), item.getListingId().longValue());
    assertEquals(ProductCode.RAW_NEST, item.getProductCode());
    assertEquals(HUNDRED, item.getGrams());
    assertEquals(false, item.isSugar());
    assertEquals(true, item.isDriedApple());
  }

  @Test
  void sellerIdsOfCartHaveEachSellerOnce() throws Exception {
    List<Post> sellerPosts = api.newSellerWithTwoPosts(GRAMS_500, null);
    Post otherSellerPost = api.newPost(GRAMS_500, null);
    Buyer buyer = api.newBuyer();
    api.putCartItem(buyer, sellerPosts.get(0), ProductCode.RAW_NEST, FIFTY);
    api.putCartItem(buyer, sellerPosts.get(1), ProductCode.RAW_NEST, FIFTY);
    api.putCartItem(buyer, otherSellerPost, ProductCode.RAW_NEST, FIFTY);

    List<Long> sellerIds = cartItems.findSellerIdsOfCart(buyer.id());

    Set<Long> expected = new HashSet<>(Arrays.asList(sellerPosts.get(0).sellerId(),
        otherSellerPost.sellerId()));
    assertEquals(expected, new HashSet<>(sellerIds));
    assertEquals(SELLER_COUNT, sellerIds.size());
  }
}
