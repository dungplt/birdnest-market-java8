package com.birdnest.market.order.service;

import com.birdnest.market.order.dto.CartItemRequest;
import com.birdnest.market.order.dto.CartResponse;

/** The cart of a buyer: the items, the live prices, and the changes of the items. */
public interface CartService {

  /**
   * Returns the cart of a buyer with the live prices.
   *
   * @param buyerId the buyer ID
   * @return the cart
   */
  CartResponse get(Long buyerId);

  /**
   * Adds an item to the cart, or replaces the item of the same post and type. The grams are checked
   * against the post line, but no stock moves.
   *
   * @param buyerId the buyer ID
   * @param request the post, the type, the grams, and the add-ons
   * @return the cart
   */
  CartResponse putItem(Long buyerId, CartItemRequest request);

  /**
   * Removes one item of the cart. An item that is not in the cart is not an error.
   *
   * @param buyerId the buyer ID
   * @param listingId the post ID
   * @param productCode the product type text
   * @return the cart
   */
  CartResponse removeItem(Long buyerId, Long listingId, String productCode);

  /**
   * Removes all items of the cart of a buyer.
   *
   * @param buyerId the buyer ID
   * @return the empty cart
   */
  CartResponse clear(Long buyerId);
}
