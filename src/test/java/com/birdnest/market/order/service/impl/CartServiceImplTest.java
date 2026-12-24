package com.birdnest.market.order.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.QuantityUnit;
import com.birdnest.market.listing.dto.QuantityRequest;
import com.birdnest.market.listing.dto.SellerResponse;
import com.birdnest.market.listing.entity.Listing;
import com.birdnest.market.listing.entity.ListingLine;
import com.birdnest.market.listing.repository.ListingRepository;
import com.birdnest.market.listing.service.ListingViews;
import com.birdnest.market.order.dto.CartItemRequest;
import com.birdnest.market.order.dto.CartResponse;
import com.birdnest.market.order.entity.CartItem;
import com.birdnest.market.order.repository.CartItemRepository;
import com.birdnest.market.product.entity.ProductCode;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** Unit tests of the cart rules, with mocked data access. */
class CartServiceImplTest {

  private static final long BUYER_ID = 9L;
  private static final long SELLER_ID = 7L;
  private static final long LISTING_ID = 12L;
  private static final long FIFTY = 50L;
  private static final long HUNDRED = 100L;
  private static final long POST_GRAMS = 500L;
  private static final long RAW_PRICE = 1800000L;
  private static final long CLEANED_PRICE = 2700000L;
  private static final long RAW_TOTAL = 900000L;
  private static final long CLEANED_TOTAL = 2700000L;
  private static final long CART_TOTAL = 3600000L;
  private static final long ROUNDING_PRICE = 3L;
  private static final long ROUNDED_TOTAL = 2L;
  private static final String SELLER_NAME = "Nest Shop";
  private static final String POST_TITLE = "Nest post";
  private static final Instant NOW = Instant.parse("2026-12-15T03:00:00Z");

  private final CartItemRepository cartItems = mock(CartItemRepository.class);
  private final ListingRepository listings = mock(ListingRepository.class);
  private final AppUserRepository users = mock(AppUserRepository.class);
  private final ListingViews listingViews = mock(ListingViews.class);

  @Test
  void lineTotalOfCartItemRoundsHalfUp() {
    Listing post = post(ROUNDING_PRICE, POST_GRAMS, null);
    stubPost(post);
    CartItem item = new CartItem(BUYER_ID, LISTING_ID, ProductCode.RAW_NEST, FIFTY, true, true,
        NOW);
    when(cartItems.findByBuyerId(BUYER_ID)).thenReturn(Collections.singletonList(item));

    CartResponse cart = service().get(BUYER_ID);

    assertEquals(ROUNDED_TOTAL, cart.getItems().get(0).getLineTotal());
    assertEquals(ROUNDED_TOTAL, cart.getTotalAmount());
  }

  @Test
  void cartTotalIsSumOfLiveLineTotals() {
    Listing post = post(RAW_PRICE, POST_GRAMS, CLEANED_PRICE);
    stubPost(post);
    List<CartItem> items = Arrays.asList(
        new CartItem(BUYER_ID, LISTING_ID, ProductCode.RAW_NEST, FIFTY, true, true, NOW),
        new CartItem(BUYER_ID, LISTING_ID, ProductCode.CLEANED_NEST, HUNDRED, true, true, NOW));
    when(cartItems.findByBuyerId(BUYER_ID)).thenReturn(items);

    CartResponse cart = service().get(BUYER_ID);

    assertEquals(RAW_TOTAL, cart.getItems().get(0).getLineTotal());
    assertEquals(CLEANED_TOTAL, cart.getItems().get(1).getLineTotal());
    assertEquals(CART_TOTAL, cart.getTotalAmount());
  }

  @Test
  void addOnFlagsDefaultToTrue() {
    stubPost(post(RAW_PRICE, POST_GRAMS, null));
    when(cartItems.findByBuyerIdAndListingIdAndProductCode(BUYER_ID, LISTING_ID,
        ProductCode.RAW_NEST)).thenReturn(Optional.empty());
    CartItemRequest request = request(FIFTY);

    service().putItem(BUYER_ID, request);

    ArgumentCaptor<CartItem> saved = ArgumentCaptor.forClass(CartItem.class);
    verify(cartItems).save(saved.capture());
    assertTrue(saved.getValue().isSugar());
    assertTrue(saved.getValue().isDriedApple());
  }

  private CartServiceImpl service() {
    Map<Long, SellerResponse> sellers = new HashMap<>();
    sellers.put(SELLER_ID, new SellerResponse(SELLER_ID, SELLER_NAME, null, null));
    when(users.findAllById(any())).thenReturn(Collections.emptyList());
    when(listingViews.sellers(any())).thenReturn(sellers);
    return new CartServiceImpl(cartItems, listings, users, listingViews,
        Clock.fixed(NOW, ZoneOffset.UTC));
  }

  private void stubPost(Listing post) {
    when(listings.findById(LISTING_ID)).thenReturn(Optional.of(post));
    when(listings.findPublicById(LISTING_ID)).thenReturn(Optional.of(post));
  }

  private static Listing post(long rawPrice, long rawGrams, Long cleanedPrice) {
    Listing post = new Listing();
    post.setSellerId(SELLER_ID);
    post.setTitle(POST_TITLE);
    post.setActive(true);
    post.getLines().add(new ListingLine(ProductCode.RAW_NEST, rawPrice, rawGrams));
    if (cleanedPrice != null) {
      post.getLines().add(new ListingLine(ProductCode.CLEANED_NEST, cleanedPrice, POST_GRAMS));
    }
    return post;
  }

  private static CartItemRequest request(long grams) {
    QuantityRequest quantity = new QuantityRequest();
    quantity.setAmount(BigDecimal.valueOf(grams));
    quantity.setUnit(QuantityUnit.G);
    CartItemRequest request = new CartItemRequest();
    request.setListingId(LISTING_ID);
    request.setProductCode(ProductCode.RAW_NEST.name());
    request.setQuantity(quantity);
    return request;
  }
}
