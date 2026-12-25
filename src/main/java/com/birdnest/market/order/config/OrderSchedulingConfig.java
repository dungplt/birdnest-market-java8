package com.birdnest.market.order.config;

import com.birdnest.market.order.service.OrderExpiryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Runs the order expiry job every hour. The job is off when {@code app.order.expiry-enabled} is
 * false. The delay is {@code app.order.expiry-interval}, an ISO-8601 duration such as {@code PT1H}.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(
    name = "app.order.expiry-enabled", havingValue = "true", matchIfMissing = true)
public class OrderSchedulingConfig {

  private static final Logger LOG = LoggerFactory.getLogger(OrderSchedulingConfig.class);

  private final OrderExpiryService expiry;

  /**
   * Creates the configuration.
   *
   * @param expiry the service that expires the overdue orders
   */
  public OrderSchedulingConfig(OrderExpiryService expiry) {
    this.expiry = expiry;
  }

  /**
   * Expires the overdue orders. An exception is logged, so the job keeps running at the next
   * interval.
   */
  @Scheduled(fixedDelayString = "${app.order.expiry-interval}")
  public void expireOverdueOrders() {
    try {
      int expired = expiry.expireOverdue();
      if (expired > 0) {
        LOG.info("Expired {} overdue orders.", expired);
      }
    } catch (RuntimeException e) {
      LOG.error("The order expiry job failed. It runs again at the next interval.", e);
    }
  }
}
