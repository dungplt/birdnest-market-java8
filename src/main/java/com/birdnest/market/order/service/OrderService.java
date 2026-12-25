package com.birdnest.market.order.service;

import com.birdnest.market.common.PageResponse;
import com.birdnest.market.order.dto.CheckoutRequest;
import com.birdnest.market.order.dto.CheckoutResponse;
import com.birdnest.market.order.dto.OrderResponse;
import com.birdnest.market.order.entity.OrderStatus;

/** Buyer side of the direct orders: checkout, list, read, cancel, and confirm receipt. */
public interface OrderService {

  /**
   * Checks out the cart of a buyer. One COD order is made for each seller in the cart, all or
   * nothing. The ordered grams leave the post lines at once, and the bought items leave the cart.
   *
   * @param buyerId the buyer ID
   * @param request the optional address, phone, and payment method
   * @return the new orders, one for each seller, by seller ID
   */
  CheckoutResponse checkout(Long buyerId, CheckoutRequest request);

  /**
   * Returns one page of the orders of a buyer, newest first.
   *
   * @param buyerId the buyer ID
   * @param status the status to keep, or null for all
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page of orders
   */
  PageResponse<OrderResponse> listOwn(Long buyerId, OrderStatus status, Integer page,
      Integer size);

  /**
   * Reads one order. The buyer and the seller of the order can read it.
   *
   * @param userId the caller ID
   * @param orderId the order ID
   * @return the order
   */
  OrderResponse get(Long userId, Long orderId);

  /**
   * Cancels an order of the buyer in PLACED. The held grams go back to the post line.
   *
   * @param buyerId the buyer ID
   * @param orderId the order ID
   * @return the order in CANCELLED
   */
  OrderResponse cancel(Long buyerId, Long orderId);

  /**
   * Confirms the receipt of a delivered order. The seller stock is lowered and the order is
   * COMPLETED.
   *
   * @param buyerId the buyer ID
   * @param orderId the order ID
   * @return the order in COMPLETED
   */
  OrderResponse confirmReceipt(Long buyerId, Long orderId);
}
