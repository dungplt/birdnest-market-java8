package com.birdnest.market.order.dto;

import java.util.List;

/** The result of a checkout: one order for each seller, by seller ID. */
public class CheckoutResponse {

  private final List<OrderResponse> orders;

  /**
   * Creates the response.
   *
   * @param orders the orders made by the checkout
   */
  public CheckoutResponse(List<OrderResponse> orders) {
    this.orders = orders;
  }

  public List<OrderResponse> getOrders() {
    return orders;
  }
}
