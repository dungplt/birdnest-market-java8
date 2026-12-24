package com.birdnest.market.order.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.listing.entity.Listing;
import com.birdnest.market.listing.entity.ListingLine;
import com.birdnest.market.listing.repository.ListingRepository;
import com.birdnest.market.order.dto.CheckoutRequest;
import com.birdnest.market.order.entity.CartItem;
import com.birdnest.market.order.entity.CustomerOrder;
import com.birdnest.market.order.repository.CartItemRepository;
import com.birdnest.market.order.repository.OrderRepository;
import com.birdnest.market.order.service.OrderLocks;
import com.birdnest.market.order.service.OrderStock;
import com.birdnest.market.order.service.OrderViews;
import com.birdnest.market.product.entity.ProductCode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mockito;

/** Unit tests of the checkout rules of an order, with mocked data access. */
class OrderServiceImplTest {

  private static final long LISTING_ID = 12L;
  private static final long SELLER_ID = 7L;
  private static final long BUYER_ID = 9L;
  private static final long RAW_PRICE = 1800000L;
  private static final long CLEANED_PRICE = 2700000L;
  private static final long ROUNDING_PRICE = 1800001L;
  private static final long POST_GRAMS = 500L;
  private static final long FIFTY = 50L;
  private static final long HUNDRED = 100L;
  private static final long RAW_TOTAL = 900000L;
  private static final long CLEANED_TOTAL = 2700000L;
  private static final long ROUNDED_TOTAL = 900001L;
  private static final long ORDER_TOTAL = 3600000L;
  private static final String ADDRESS = "1 Test Street";
  private static final String PHONE = "+84900000002";
  private static final Instant NOW = Instant.parse("2026-12-15T03:00:00Z");
  private static final long OTHER_SELLER_ID = 3L;
  private static final long OTHER_LISTING_ID = 13L;

  private ListingLine rawLine;
  private final OrderRepository orders = mock(OrderRepository.class);
  private final ListingRepository listings = mock(ListingRepository.class);
  private final AppUserRepository users = mock(AppUserRepository.class);
  private final CartItemRepository cartItems = mock(CartItemRepository.class);
  private final OrderLocks locks = mock(OrderLocks.class);
  private final OrderStock stock = mock(OrderStock.class);
  private final OrderViews views = mock(OrderViews.class);
  private final OrderServiceImpl service = new OrderServiceImpl(orders, listings, users,
      cartItems, locks, stock, views, Clock.fixed(NOW, ZoneOffset.UTC));

  @Test
  void checkoutRoundsLineTotalHalfUp() {
    givenPost(ROUNDING_PRICE, 0L, POST_GRAMS, 0L);
    givenCart(cartItem(ProductCode.RAW_NEST, FIFTY));

    service.checkout(BUYER_ID, new CheckoutRequest());

    CustomerOrder saved = savedOrder();
    assertEquals(ROUNDED_TOTAL, saved.getLines().get(0).getLineTotal());
    assertEquals(ROUNDED_TOTAL, saved.getTotalAmount());
  }

  @Test
  void checkoutTotalIsSumOfLines() {
    givenPost(RAW_PRICE, CLEANED_PRICE, POST_GRAMS, POST_GRAMS);
    givenCart(cartItem(ProductCode.RAW_NEST, FIFTY), cartItem(ProductCode.CLEANED_NEST, HUNDRED));

    service.checkout(BUYER_ID, new CheckoutRequest());

    CustomerOrder saved = savedOrder();
    assertEquals(RAW_TOTAL, saved.getLines().get(0).getLineTotal());
    assertEquals(CLEANED_TOTAL, saved.getLines().get(1).getLineTotal());
    assertEquals(ORDER_TOTAL, saved.getTotalAmount());
  }

  @Test
  void locksBuyerAndSellersInAscendingIdOrder() {
    givenPost(RAW_PRICE, 0L, POST_GRAMS, 0L);
    givenCart(cartItem(ProductCode.RAW_NEST, FIFTY));
    when(cartItems.findSellerIdsOfCart(BUYER_ID))
        .thenReturn(Arrays.asList(SELLER_ID, OTHER_SELLER_ID));

    service.checkout(BUYER_ID, new CheckoutRequest());

    InOrder order = Mockito.inOrder(users);
    order.verify(users).lockById(OTHER_SELLER_ID);
    order.verify(users).lockById(SELLER_ID);
    order.verify(users).lockById(BUYER_ID);
  }

  @Test
  void locksSellersBeforeLoadingPosts() {
    givenPost(RAW_PRICE, 0L, POST_GRAMS, 0L);
    givenCart(cartItem(ProductCode.RAW_NEST, FIFTY));

    service.checkout(BUYER_ID, new CheckoutRequest());

    InOrder order = Mockito.inOrder(users, listings);
    order.verify(users).lockById(SELLER_ID);
    order.verify(listings).findPublicById(LISTING_ID);
  }

  @Test
  void refusesWhenCartChangedDuringCheckout() {
    givenPost(RAW_PRICE, 0L, POST_GRAMS, 0L);
    when(cartItems.findSellerIdsOfCart(BUYER_ID)).thenReturn(Collections.singletonList(SELLER_ID));
    // An item of another seller was added after the first read of the seller IDs.
    when(listings.findSellerIdById(OTHER_LISTING_ID)).thenReturn(Optional.of(OTHER_SELLER_ID));
    when(cartItems.findByBuyerId(BUYER_ID)).thenReturn(Arrays.asList(
        cartItem(ProductCode.RAW_NEST, FIFTY), cartItemOn(OTHER_LISTING_ID, ProductCode.RAW_NEST)));

    BusinessException error = assertThrows(BusinessException.class,
        () -> service.checkout(BUYER_ID, new CheckoutRequest()));

    assertEquals(ErrorCode.CART_CHANGED, error.getErrorCode());
    verify(orders, never()).save(any(CustomerOrder.class));
  }

  @Test
  void checkoutRefusesWhenLineMissing() {
    givenPost(RAW_PRICE, 0L, POST_GRAMS, 0L);
    givenCart(cartItem(ProductCode.CLEANED_NEST, FIFTY));

    BusinessException error = assertThrows(BusinessException.class,
        () -> service.checkout(BUYER_ID, new CheckoutRequest()));

    assertEquals(ErrorCode.LINE_QUANTITY_NOT_ENOUGH, error.getErrorCode());
    verify(orders, never()).save(any(CustomerOrder.class));
    assertEquals(POST_GRAMS, rawLine.getGrams());
  }

  /** Puts the items in the cart of the buyer. All items are on the post of {@link #givenPost}. */
  private void givenCart(CartItem... items) {
    when(cartItems.findSellerIdsOfCart(BUYER_ID)).thenReturn(Collections.singletonList(SELLER_ID));
    when(cartItems.findByBuyerId(BUYER_ID)).thenReturn(Arrays.asList(items));
  }

  private static CartItem cartItem(ProductCode code, long grams) {
    return cartItemOn(LISTING_ID, code, grams);
  }

  private static CartItem cartItemOn(long listingId, ProductCode code) {
    return cartItemOn(listingId, code, FIFTY);
  }

  private static CartItem cartItemOn(long listingId, ProductCode code, long grams) {
    return new CartItem(BUYER_ID, listingId, code, grams, true, true, NOW);
  }

  /** Sets up a post. A cleaned price of 0 means that the post has no cleaned line. */
  private void givenPost(long rawPrice, long cleanedPrice, long rawGrams, long cleanedGrams) {
    Listing post = new Listing();
    post.setTitle("Nest post");
    post.setSellerId(SELLER_ID);
    rawLine = new ListingLine(ProductCode.RAW_NEST, rawPrice, rawGrams);
    post.getLines().add(rawLine);
    if (cleanedPrice > 0L) {
      post.getLines().add(new ListingLine(ProductCode.CLEANED_NEST, cleanedPrice, cleanedGrams));
    }
    AppUser buyer = new AppUser();
    buyer.setDefaultAddress(ADDRESS);
    buyer.setPhone(PHONE);
    when(listings.findSellerIdById(LISTING_ID)).thenReturn(Optional.of(SELLER_ID));
    when(listings.findPublicById(LISTING_ID)).thenReturn(Optional.of(post));
    when(users.findById(BUYER_ID)).thenReturn(Optional.of(buyer));
  }

  private CustomerOrder savedOrder() {
    ArgumentCaptor<CustomerOrder> captor = ArgumentCaptor.forClass(CustomerOrder.class);
    verify(orders).save(captor.capture());
    return captor.getValue();
  }
}
