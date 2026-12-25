package com.birdnest.market.order.service;

/**
 * Handles the orders of a seller whose seller flag was removed. It is called by the account
 * service, in the same transaction, after the seller row is locked.
 */
public interface SellerRevocation {

  /**
   * Cancels the PLACED and SELLER_CONFIRMED orders of the seller and gives the grams back. The
   * SHIPPING orders stay. Notifications go to the buyers and to the seller.
   *
   * @param sellerId the seller ID
   * @param reason the reason text of the revoke
   */
  void onSellerRevoked(Long sellerId, String reason);
}
