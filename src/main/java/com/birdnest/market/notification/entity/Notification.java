package com.birdnest.market.notification.entity;

import java.time.Instant;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * A notification for one user. Maps table {@code notification}. The user ID has no foreign key
 * (see V9).
 */
@Entity
@Table(name = "notification")
public class Notification {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "user_id")
  private Long userId;

  @Column(name = "order_id")
  private Long orderId;

  @Enumerated(EnumType.STRING)
  @Column(name = "type")
  private NotificationType type;

  @Column(name = "reason")
  private String reason;

  @Column(name = "created_at")
  private Instant createdAt;

  /** Creates an empty entity for JPA. */
  public Notification() {}

  /**
   * Creates a notification for a new row.
   *
   * @param userId the user who gets the notification
   * @param orderId the order of the notification, or null for none
   * @param type the kind of the notification
   * @param reason the reason text
   * @param createdAt the time of the notification
   */
  public Notification(Long userId, Long orderId, NotificationType type, String reason,
      Instant createdAt) {
    this.userId = userId;
    this.orderId = orderId;
    this.type = type;
    this.reason = reason;
    this.createdAt = createdAt;
  }

  public Long getId() {
    return id;
  }

  public Long getUserId() {
    return userId;
  }

  public Long getOrderId() {
    return orderId;
  }

  public NotificationType getType() {
    return type;
  }

  public String getReason() {
    return reason;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
