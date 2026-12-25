package com.birdnest.market.order.service;

/** Expires the PLACED orders that the seller did not confirm in time. */
public interface OrderExpiryService {

  /**
   * Expires each PLACED order that is older than the order confirm timeout, and gives its grams
   * back. Each order has its own transaction, so one failure does not stop the others. Returns 0
   * and changes nothing when the timeout setting has no value.
   *
   * @return the number of orders expired
   */
  int expireOverdue();
}
