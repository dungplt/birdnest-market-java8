package com.birdnest.market.notification.entity;

/** The kind of a notification. The name is stored in the table. */
public enum NotificationType {

  /** To the seller: the seller flag was removed. The reason is the revoke reason. */
  SELLER_REVOKED,

  /** To the seller: one SHIPPING order of the revoked seller. The seller can still deliver it. */
  SELLER_REVOKED_DELIVER_ORDER,

  /** To the buyer: the PLACED or SELLER_CONFIRMED order was cancelled by the revoke. */
  ORDER_CANCELLED_SELLER_REVOKED,

  /** To the buyer: the SHIPPING order stays, and the seller was revoked. */
  ORDER_SHIPPING_SELLER_REVOKED
}
