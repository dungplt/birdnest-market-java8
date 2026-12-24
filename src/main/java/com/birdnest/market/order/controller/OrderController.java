package com.birdnest.market.order.controller;

import com.birdnest.market.common.PageResponse;
import com.birdnest.market.order.dto.OrderResponse;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.order.service.OrderService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints of the buyer side of the direct orders, and the read of one order. */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

  private final OrderService orderService;

  /**
   * Creates the controller.
   *
   * @param orderService the order logic
   */
  public OrderController(OrderService orderService) {
    this.orderService = orderService;
  }

  /**
   * Lists the orders of the caller as a buyer, newest first.
   *
   * @param jwt the access token of the caller
   * @param status the status to keep, or empty for all
   * @param page the page index, from 0
   * @param size the page size
   * @return the page of orders
   */
  @GetMapping
  public PageResponse<OrderResponse> listOwn(@AuthenticationPrincipal Jwt jwt,
      @RequestParam(value = "status", required = false) OrderStatus status,
      @RequestParam(value = "page", required = false) Integer page,
      @RequestParam(value = "size", required = false) Integer size) {
    return orderService.listOwn(Long.valueOf(jwt.getSubject()), status, page, size);
  }

  /**
   * Reads one order. The buyer and the seller of the order can read it.
   *
   * @param jwt the access token of the caller
   * @param id the order ID in the path
   * @return the order
   */
  @GetMapping("/{id}")
  public OrderResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
    return orderService.get(Long.valueOf(jwt.getSubject()), id);
  }

  /**
   * Cancels an order of the caller in PLACED.
   *
   * @param jwt the access token of the caller
   * @param id the order ID in the path
   * @return the order in CANCELLED
   */
  @PostMapping("/{id}/cancel")
  public OrderResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
    return orderService.cancel(Long.valueOf(jwt.getSubject()), id);
  }

  /**
   * Confirms the receipt of a delivered order of the caller.
   *
   * @param jwt the access token of the caller
   * @param id the order ID in the path
   * @return the order in COMPLETED
   */
  @PostMapping("/{id}/confirm-receipt")
  public OrderResponse confirmReceipt(@AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") Long id) {
    return orderService.confirmReceipt(Long.valueOf(jwt.getSubject()), id);
  }
}
