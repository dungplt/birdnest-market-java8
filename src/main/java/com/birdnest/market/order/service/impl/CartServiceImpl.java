package com.birdnest.market.order.service.impl;

import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.Money;
import com.birdnest.market.common.Quantities;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.listing.dto.SellerResponse;
import com.birdnest.market.listing.entity.Listing;
import com.birdnest.market.listing.entity.ListingLine;
import com.birdnest.market.listing.repository.ListingRepository;
import com.birdnest.market.listing.service.ListingViews;
import com.birdnest.market.order.dto.CartItemRequest;
import com.birdnest.market.order.dto.CartItemResponse;
import com.birdnest.market.order.dto.CartResponse;
import com.birdnest.market.order.entity.CartItem;
import com.birdnest.market.order.repository.CartItemRepository;
import com.birdnest.market.order.service.CartService;
import com.birdnest.market.product.entity.ProductCode;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The cart of a buyer. An add checks the grams against the post line, but it takes no lock and
 * moves no stock. The view reads the live price of each post line.
 */
@Service
public class CartServiceImpl implements CartService {

  private final CartItemRepository cartItems;
  private final ListingRepository listings;
  private final AppUserRepository users;
  private final ListingViews listingViews;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param cartItems data access for cart items
   * @param listings data access for posts
   * @param users data access for users, to read the sellers
   * @param listingViews builds the seller block of a post
   * @param clock the clock for all times
   */
  public CartServiceImpl(CartItemRepository cartItems, ListingRepository listings,
      AppUserRepository users, ListingViews listingViews, Clock clock) {
    this.cartItems = cartItems;
    this.listings = listings;
    this.users = users;
    this.listingViews = listingViews;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  @Override
  public CartResponse get(Long buyerId) {
    return view(buyerId);
  }

  @Transactional
  @Override
  public CartResponse putItem(Long buyerId, CartItemRequest request) {
    Long listingId = request.getListingId();
    Listing post = listings.findPublicById(listingId)
        .orElseThrow(() -> new BusinessException(ErrorCode.LISTING_NOT_FOUND));
    if (buyerId.equals(post.getSellerId())) {
      throw new BusinessException(ErrorCode.OWN_LISTING);
    }
    ProductCode code = ProductCode.parse(request.getProductCode());
    ListingLine postLine = lineOf(post, code)
        .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_FAILED));
    long grams = Quantities.toGrams(request.getQuantity().getAmount(),
        request.getQuantity().getUnit());
    if (grams < ValidationLimits.STOCK_STEP_GRAMS) {
      throw new BusinessException(ErrorCode.QUANTITY_INVALID);
    }
    if (grams > postLine.getGrams()) {
      throw new BusinessException(ErrorCode.LINE_QUANTITY_NOT_ENOUGH,
          "Only " + Quantities.toResponse(postLine.getGrams()).getText() + " left.");
    }
    boolean sugar = orTrue(request.getSugar());
    boolean driedApple = orTrue(request.getDriedApple());
    Instant now = Instant.now(clock);
    Optional<CartItem> existing =
        cartItems.findByBuyerIdAndListingIdAndProductCode(buyerId, listingId, code);
    if (existing.isPresent()) {
      CartItem item = existing.get();
      item.setGrams(grams);
      item.setSugar(sugar);
      item.setDriedApple(driedApple);
      item.setUpdatedAt(now);
    } else {
      cartItems.save(new CartItem(buyerId, listingId, code, grams, sugar, driedApple, now));
    }
    return view(buyerId);
  }

  @Transactional
  @Override
  public CartResponse removeItem(Long buyerId, Long listingId, String productCode) {
    ProductCode code = ProductCode.parse(productCode);
    cartItems.deleteByBuyerIdAndListingIdAndProductCode(buyerId, listingId, code);
    return view(buyerId);
  }

  @Transactional
  @Override
  public CartResponse clear(Long buyerId) {
    cartItems.deleteByBuyerId(buyerId);
    return view(buyerId);
  }

  /**
   * Builds the cart view. The posts are read once each. An item of a post that is not public, or
   * whose line is gone, shows a price of 0 and no availability. The seller block comes from the
   * post, so it stays for a switched-off post too.
   */
  private CartResponse view(Long buyerId) {
    List<CartItem> sorted = cartItems.findByBuyerId(buyerId).stream()
        .sorted(Comparator.comparing(CartItem::getListingId)
            .thenComparing(CartItem::getProductCode))
        .collect(Collectors.toList());
    Map<Long, Listing> posts = new HashMap<>();
    Set<Long> publicPosts = new HashSet<>();
    for (CartItem item : sorted) {
      Long listingId = item.getListingId();
      if (!posts.containsKey(listingId)) {
        // The foreign key of cart_item keeps the post row, so the lookup finds it.
        posts.put(listingId, listings.findById(listingId)
            .orElseThrow(() -> new IllegalStateException("The post of a cart item is missing.")));
        if (listings.findPublicById(listingId).isPresent()) {
          publicPosts.add(listingId);
        }
      }
    }
    List<Long> sellerIds = posts.values().stream().map(Listing::getSellerId).distinct()
        .collect(Collectors.toList());
    Map<Long, SellerResponse> sellers = listingViews.sellers(users.findAllById(sellerIds));
    List<CartItemResponse> items = new ArrayList<>();
    long total = 0L;
    for (CartItem item : sorted) {
      Listing post = posts.get(item.getListingId());
      Optional<ListingLine> postLine = publicPosts.contains(item.getListingId())
          ? lineOf(post, item.getProductCode())
          : Optional.empty();
      long price = postLine.map(ListingLine::getPricePer100g).orElse(0L);
      long availableGrams = postLine.map(ListingLine::getGrams).orElse(0L);
      long lineTotal = postLine.isPresent() ? Money.lineTotal(price, item.getGrams()) : 0L;
      total += lineTotal;
      items.add(new CartItemResponse(item.getListingId(), post.getTitle(),
          sellers.get(post.getSellerId()), item.getProductCode().name(), price,
          Quantities.toResponse(item.getGrams()), item.isSugar(), item.isDriedApple(), lineTotal,
          postLine.isPresent() && item.getGrams() <= availableGrams, availableGrams));
    }
    return new CartResponse(items, total);
  }

  private static Optional<ListingLine> lineOf(Listing post, ProductCode code) {
    return post.getLines().stream().filter(line -> line.getProductCode() == code).findFirst();
  }

  /** An add-on that is not sent is on. */
  private static boolean orTrue(Boolean value) {
    return value == null || value;
  }
}
