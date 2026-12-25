package com.birdnest.market.order.service;

import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.order.entity.CustomerOrder;
import com.birdnest.market.order.repository.OrderRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Takes the locks of an order in the fixed order: the seller row first, then the order row. The
 * seller row is locked before any entity is loaded, so a waiting request reads the new stock and
 * the new status.
 */
@Component
public class OrderLocks {

  private final OrderRepository orders;
  private final AppUserRepository users;

  /**
   * Creates the helper.
   *
   * @param orders data access for orders
   * @param users data access for users, to lock the seller row
   */
  public OrderLocks(OrderRepository orders, AppUserRepository users) {
    this.orders = orders;
    this.users = users;
  }

  /**
   * Locks the seller row and the order row, and returns the order with its lines. The seller is
   * locked with {@code lockById}, not with the CR-4 seller lock. So an action on an order still
   * works after the seller was revoked or locked. The caller runs this in a transaction, and the
   * locks end with it.
   *
   * @param orderId the order ID
   * @return the locked order
   * @throws BusinessException ORD-001 when no order has this ID
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public CustomerOrder lockOrder(Long orderId) {
    Long sellerId = orders.findSellerIdById(orderId)
        .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
    // The lock is the point of this call. The seller row itself is not needed.
    users.lockById(sellerId);
    return orders.findByIdForUpdate(orderId)
        .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
  }
}
