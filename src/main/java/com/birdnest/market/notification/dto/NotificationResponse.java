package com.birdnest.market.notification.dto;

import com.birdnest.market.notification.entity.Notification;
import java.time.Instant;

/** One notification in the API format. */
public class NotificationResponse {

  private final long id;
  private final String type;
  private final Long orderId;
  private final String reason;
  private final Instant createdAt;

  private NotificationResponse(Notification notification) {
    this.id = notification.getId();
    this.type = notification.getType().name();
    this.orderId = notification.getOrderId();
    this.reason = notification.getReason();
    this.createdAt = notification.getCreatedAt();
  }

  /**
   * Builds the API format of a notification.
   *
   * @param notification the notification
   * @return the response
   */
  public static NotificationResponse from(Notification notification) {
    return new NotificationResponse(notification);
  }

  public long getId() {
    return id;
  }

  public String getType() {
    return type;
  }

  public Long getOrderId() {
    return orderId;
  }

  public String getReason() {
    return reason;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
