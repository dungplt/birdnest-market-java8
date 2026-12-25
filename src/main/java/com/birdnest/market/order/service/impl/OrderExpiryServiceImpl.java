package com.birdnest.market.order.service.impl;

import com.birdnest.market.order.entity.CustomerOrder;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.order.repository.OrderRepository;
import com.birdnest.market.order.service.OrderExpiryService;
import com.birdnest.market.order.service.OrderLocks;
import com.birdnest.market.order.service.OrderStock;
import com.birdnest.market.setting.entity.PlatformSetting;
import com.birdnest.market.setting.entity.SettingKey;
import com.birdnest.market.setting.repository.PlatformSettingRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Expires the overdue PLACED orders. The method has no transaction of its own: each order is
 * expired in its own transaction, so one failure does not undo the others.
 */
@Service
public class OrderExpiryServiceImpl implements OrderExpiryService {

  private static final Logger LOG = LoggerFactory.getLogger(OrderExpiryServiceImpl.class);

  private final OrderRepository orders;
  private final PlatformSettingRepository settings;
  private final OrderLocks locks;
  private final OrderStock stock;
  private final Clock clock;
  private final TransactionTemplate transaction;

  /**
   * Creates the service.
   *
   * @param orders data access for orders
   * @param settings data access for the platform settings
   * @param locks takes the seller and order locks
   * @param stock gives the grams back to the post lines
   * @param clock the clock for all times
   * @param transactions the transaction manager, for one transaction per order
   */
  public OrderExpiryServiceImpl(OrderRepository orders, PlatformSettingRepository settings,
      OrderLocks locks, OrderStock stock, Clock clock, PlatformTransactionManager transactions) {
    this.orders = orders;
    this.settings = settings;
    this.locks = locks;
    this.stock = stock;
    this.clock = clock;
    this.transaction = new TransactionTemplate(transactions);
  }

  /**
   * Expires each PLACED order that is older than the order confirm timeout, and gives its grams
   * back. Each order has its own transaction, so one failure does not stop the others. Returns 0
   * and changes nothing when the timeout setting has no value.
   *
   * @return the number of orders expired
   */
  @Override
  public int expireOverdue() {
    // The platform setting service is for the ADMIN only, so the job reads the repository.
    Integer days = settings.findById(SettingKey.ORDER_CONFIRM_TIMEOUT_DAYS.getCode())
        .map(PlatformSetting::getSettingValue)
        .orElse(null);
    if (days == null) {
      return 0;
    }
    Instant cutoff = Instant.now(clock).minus(Duration.ofDays(days));
    // Only IDs are read here. No order entity is loaded before its lock is taken.
    List<Long> ids = orders.findIdsByStatusCreatedBefore(OrderStatus.PLACED, cutoff);
    int expired = 0;
    for (Long id : ids) {
      try {
        if (Boolean.TRUE.equals(transaction.execute(status -> expireLocked(id)))) {
          expired++;
        }
      } catch (RuntimeException e) {
        LOG.error("Could not expire order {}. The job skips it.", id, e);
      }
    }
    return expired;
  }

  /**
   * Locks the order, checks that it is still PLACED, and expires it. Runs inside one transaction.
   *
   * @param orderId the order ID
   * @return true when the order was expired, false when its status had changed
   */
  private boolean expireLocked(Long orderId) {
    CustomerOrder order = locks.lockOrder(orderId);
    if (order.getStatus() != OrderStatus.PLACED) {
      return false;
    }
    stock.giveBack(order);
    order.setStatus(OrderStatus.EXPIRED);
    order.setUpdatedAt(Instant.now(clock));
    return true;
  }
}
