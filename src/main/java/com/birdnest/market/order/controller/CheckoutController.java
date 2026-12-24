package com.birdnest.market.order.controller;

import com.birdnest.market.order.dto.CheckoutRequest;
import com.birdnest.market.order.dto.CheckoutResponse;
import com.birdnest.market.order.service.OrderService;
import javax.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Endpoint of the checkout of the cart. */
@RestController
@RequestMapping("/api/cart")
public class CheckoutController {

  private final OrderService orderService;

  /**
   * Creates the controller.
   *
   * @param orderService the order logic
   */
  public CheckoutController(OrderService orderService) {
    this.orderService = orderService;
  }

  /**
   * Checks out the cart of the caller. The body is optional: without it, the profile and COD are
   * used.
   *
   * @param jwt the access token of the caller
   * @param request the optional address, phone, and payment method
   * @return the new orders, one for each seller
   */
  @PostMapping("/checkout")
  @ResponseStatus(HttpStatus.CREATED)
  public CheckoutResponse checkout(@AuthenticationPrincipal Jwt jwt,
      @Valid @RequestBody(required = false) CheckoutRequest request) {
    CheckoutRequest body = request == null ? new CheckoutRequest() : request;
    return orderService.checkout(Long.valueOf(jwt.getSubject()), body);
  }
}
