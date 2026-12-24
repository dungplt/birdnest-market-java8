package com.birdnest.market.order.entity;

/**
 * The status of a direct order. {@link #canGo(OrderStatus)} holds the allowed changes. Every
 * other change is refused.
 */
public enum OrderStatus {

  /** The buyer placed the order. The grams are held on the post. */
  PLACED,

  /** The seller confirmed the order. */
  SELLER_CONFIRMED,

  /** The seller shipped the order with a trip link. */
  SHIPPING,

  /** The seller marked the order as delivered. */
  DELIVERED,

  /** The buyer confirmed the receipt. The next step is COMPLETED. */
  CUSTOMER_CONFIRMED,

  /** The order is done. The seller stock is lowered. */
  COMPLETED,

  /** The buyer cancelled the order in PLACED. */
  CANCELLED,

  /** The seller rejected the order in PLACED. */
  REJECTED,

  /** The order was not confirmed in time, and the job expired it. */
  EXPIRED;

  /**
   * Tells whether the order may change from this status to the given status.
   *
   * @param to the new status
   * @return true when the change is allowed
   */
  public boolean canGo(OrderStatus to) {
    switch (this) {
      case PLACED:
        return to == SELLER_CONFIRMED || to == CANCELLED || to == REJECTED || to == EXPIRED;
      case SELLER_CONFIRMED:
        return to == SHIPPING;
      case SHIPPING:
        return to == DELIVERED;
      case DELIVERED:
        return to == CUSTOMER_CONFIRMED;
      case CUSTOMER_CONFIRMED:
        return to == COMPLETED;
      default:
        return false;
    }
  }

  /**
   * Tells whether the order still counts as committed stock. The committed grams are the grams
   * of the open orders.
   *
   * @return true for PLACED, SELLER_CONFIRMED, SHIPPING, DELIVERED, and CUSTOMER_CONFIRMED
   */
  public boolean isOpen() {
    return this == PLACED || this == SELLER_CONFIRMED || this == SHIPPING || this == DELIVERED
        || this == CUSTOMER_CONFIRMED;
  }
}
