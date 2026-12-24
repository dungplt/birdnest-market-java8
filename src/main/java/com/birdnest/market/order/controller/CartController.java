package com.birdnest.market.order.controller;

import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.order.dto.CartItemRequest;
import com.birdnest.market.order.dto.CartResponse;
import com.birdnest.market.order.service.CartService;
import javax.validation.Valid;
import javax.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints of the cart of the caller. */
@RestController
@RequestMapping("/api/cart")
@Validated
public class CartController {

  private final CartService cartService;

  /**
   * Creates the controller.
   *
   * @param cartService the cart logic
   */
  public CartController(CartService cartService) {
    this.cartService = cartService;
  }

  /**
   * Returns the cart of the caller.
   *
   * @param jwt the access token of the caller
   * @return the cart with the live prices
   */
  @GetMapping
  public CartResponse get(@AuthenticationPrincipal Jwt jwt) {
    return cartService.get(Long.valueOf(jwt.getSubject()));
  }

  /**
   * Adds an item to the cart of the caller, or replaces the item of the same post and type.
   *
   * @param jwt the access token of the caller
   * @param request the post, the type, the grams, and the add-ons
   * @return the cart
   */
  @PutMapping("/items")
  public CartResponse putItem(@AuthenticationPrincipal Jwt jwt,
      @Valid @RequestBody CartItemRequest request) {
    return cartService.putItem(Long.valueOf(jwt.getSubject()), request);
  }

  /**
   * Removes one item from the cart of the caller.
   *
   * @param jwt the access token of the caller
   * @param listingId the post ID in the path
   * @param productCode the product type in the path
   * @return the cart
   */
  @DeleteMapping("/items/{listingId}/{productCode}")
  public CartResponse removeItem(@AuthenticationPrincipal Jwt jwt,
      @PathVariable("listingId") Long listingId,
      @PathVariable("productCode") @Size(max = ValidationLimits.KEY_MAX) String productCode) {
    return cartService.removeItem(Long.valueOf(jwt.getSubject()), listingId, productCode);
  }

  /**
   * Removes all items from the cart of the caller.
   *
   * @param jwt the access token of the caller
   * @return the empty cart
   */
  @DeleteMapping
  public CartResponse clear(@AuthenticationPrincipal Jwt jwt) {
    return cartService.clear(Long.valueOf(jwt.getSubject()));
  }
}
