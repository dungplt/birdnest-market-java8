package com.birdnest.market.order.dto;

import java.util.List;

/** The cart of a buyer in the API format: the items, sorted by post and type, and the total. */
public class CartResponse {

  private final List<CartItemResponse> items;
  private final long totalAmount;

  /**
   * Creates the cart.
   *
   * @param items the items, already sorted
   * @param totalAmount the sum of the live line totals, in whole VND
   */
  public CartResponse(List<CartItemResponse> items, long totalAmount) {
    this.items = items;
    this.totalAmount = totalAmount;
  }

  public List<CartItemResponse> getItems() {
    return items;
  }

  public long getTotalAmount() {
    return totalAmount;
  }
}
