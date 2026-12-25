package com.birdnest.market.order.controller;

import com.birdnest.market.common.PageResponse;
import com.birdnest.market.order.dto.OrderResponse;
import com.birdnest.market.order.dto.TripLinkRequest;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.order.service.SellerOrderService;
import javax.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints for a seller to read the orders of own posts and to change their status. */
@RestController
@RequestMapping("/api/seller/orders")
@Validated
public class SellerOrderController {

  private final SellerOrderService sellerOrderService;

  /**
   * Creates the controller.
   *
   * @param sellerOrderService the order logic of the seller
   */
  public SellerOrderController(SellerOrderService sellerOrderService) {
    this.sellerOrderService = sellerOrderService;
  }

  /**
   * Lists the orders of the own posts of the caller, newest first.
   *
   * @param jwt the access token of the caller
   * @param status the status to keep, or nothing for all statuses
   * @param page the page index, from 0
   * @param size the page size
   * @return the page of orders
   */
  @GetMapping
  public PageResponse<OrderResponse> listOwn(@AuthenticationPrincipal Jwt jwt,
      @RequestParam(value = "status", required = false) OrderStatus status,
      @RequestParam(value = "page", required = false) Integer page,
      @RequestParam(value = "size", required = false) Integer size) {
    return sellerOrderService.listOwn(Long.valueOf(jwt.getSubject()), status, page, size);
  }

  /**
   * Confirms a placed order of the caller.
   *
   * @param jwt the access token of the caller
   * @param id the order ID in the path
   * @return the order after the change
   */
  @PostMapping("/{id}/confirm")
  public OrderResponse confirm(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
    return sellerOrderService.confirm(Long.valueOf(jwt.getSubject()), id);
  }

  /**
   * Rejects a placed order of the caller. The held grams go back to the post.
   *
   * @param jwt the access token of the caller
   * @param id the order ID in the path
   * @return the order after the change
   */
  @PostMapping("/{id}/reject")
  public OrderResponse reject(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
    return sellerOrderService.reject(Long.valueOf(jwt.getSubject()), id);
  }

  /**
   * Ships a confirmed order of the caller with a trip link.
   *
   * @param jwt the access token of the caller
   * @param id the order ID in the path
   * @param request the trip link
   * @return the order after the change
   */
  @PostMapping("/{id}/ship")
  public OrderResponse ship(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id,
      @Valid @RequestBody TripLinkRequest request) {
    return sellerOrderService.ship(Long.valueOf(jwt.getSubject()), id, request.getTripLink());
  }

  /**
   * Marks a shipping order of the caller as delivered.
   *
   * @param jwt the access token of the caller
   * @param id the order ID in the path
   * @return the order after the change
   */
  @PostMapping("/{id}/deliver")
  public OrderResponse deliver(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
    return sellerOrderService.deliver(Long.valueOf(jwt.getSubject()), id);
  }
}
