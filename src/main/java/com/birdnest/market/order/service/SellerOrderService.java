package com.birdnest.market.order.service;

import com.birdnest.market.common.PageResponse;
import com.birdnest.market.order.dto.OrderResponse;
import com.birdnest.market.order.entity.OrderStatus;

/** The seller side of an order: the list of own orders, and the status changes of the seller. */
public interface SellerOrderService {

  /**
   * Returns one page of the orders of the posts of a seller, newest first.
   *
   * @param sellerId the seller ID
   * @param status the status to keep, or null for all statuses
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page of orders
   */
  PageResponse<OrderResponse> listOwn(Long sellerId, OrderStatus status, Integer page,
      Integer size);

  /**
   * Confirms a placed order. The order becomes SELLER_CONFIRMED.
   *
   * @param sellerId the seller ID
   * @param orderId the order ID
   * @return the order after the change
   */
  OrderResponse confirm(Long sellerId, Long orderId);

  /**
   * Rejects a placed order. The order becomes REJECTED, and the held grams go back to the post.
   *
   * @param sellerId the seller ID
   * @param orderId the order ID
   * @return the order after the change
   */
  OrderResponse reject(Long sellerId, Long orderId);

  /**
   * Ships a confirmed order with a trip link. The order becomes SHIPPING.
   *
   * @param sellerId the seller ID
   * @param orderId the order ID
   * @param tripLink the trip link, already checked
   * @return the order after the change
   */
  OrderResponse ship(Long sellerId, Long orderId, String tripLink);

  /**
   * Marks a shipping order as delivered. The order becomes DELIVERED.
   *
   * @param sellerId the seller ID
   * @param orderId the order ID
   * @return the order after the change
   */
  OrderResponse deliver(Long sellerId, Long orderId);
}
