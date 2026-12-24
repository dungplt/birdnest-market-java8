package com.birdnest.market.order.service.impl;

import com.birdnest.market.notification.entity.Notification;
import com.birdnest.market.notification.entity.NotificationType;
import com.birdnest.market.notification.repository.NotificationRepository;
import com.birdnest.market.order.entity.CustomerOrder;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.order.repository.OrderRepository;
import com.birdnest.market.order.service.OrderStock;
import com.birdnest.market.order.service.SellerRevocation;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Applies a seller revoke to the open orders of the seller. The caller holds the seller row lock,
 * and every status change of an order takes that lock too, so no order changes in between.
 */
@Service
public class SellerRevocationImpl implements SellerRevocation {

  private static final Collection<OrderStatus> OPEN_STATUSES = Arrays.asList(
      OrderStatus.PLACED, OrderStatus.SELLER_CONFIRMED, OrderStatus.SHIPPING);

  private final OrderRepository orders;
  private final OrderStock stock;
  private final NotificationRepository notifications;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param orders data access for orders
   * @param stock gives the grams back to the post lines
   * @param notifications data access for notifications
   * @param clock the clock for all times
   */
  public SellerRevocationImpl(OrderRepository orders, OrderStock stock,
      NotificationRepository notifications, Clock clock) {
    this.orders = orders;
    this.stock = stock;
    this.notifications = notifications;
    this.clock = clock;
  }

  /**
   * Cancels the PLACED and SELLER_CONFIRMED orders of the seller and gives the grams back. The
   * SHIPPING orders stay. Notifications go to the buyers and to the seller.
   *
   * @param sellerId the seller ID
   * @param reason the reason text of the revoke
   */
  @Transactional(propagation = Propagation.MANDATORY)
  @Override
  public void onSellerRevoked(Long sellerId, String reason) {
    Instant now = Instant.now(clock);
    notifications.save(
        new Notification(sellerId, null, NotificationType.SELLER_REVOKED, reason, now));
    List<CustomerOrder> open = orders.findBySellerIdAndStatusIn(sellerId, OPEN_STATUSES);
    for (CustomerOrder order : open) {
      if (order.getStatus() == OrderStatus.SHIPPING) {
        notifications.save(new Notification(order.getBuyerId(), order.getId(),
            NotificationType.ORDER_SHIPPING_SELLER_REVOKED, reason, now));
        notifications.save(new Notification(sellerId, order.getId(),
            NotificationType.SELLER_REVOKED_DELIVER_ORDER, reason, now));
      } else {
        order.setStatus(OrderStatus.CANCELLED);
        order.setUpdatedAt(now);
        stock.giveBack(order);
        notifications.save(new Notification(order.getBuyerId(), order.getId(),
            NotificationType.ORDER_CANCELLED_SELLER_REVOKED, reason, now));
      }
    }
  }
}
