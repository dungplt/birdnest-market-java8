package com.birdnest.market.auth.entity;

import java.time.Instant;
import java.util.UUID;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * A refresh token row. Its ID is the {@code jti} claim of the token. Maps {@code refresh_token}.
 */
@Entity
@Table(name = "refresh_token")
public class RefreshToken {

  @Id
  @Column(name = "id")
  private UUID id;

  @Column(name = "user_id")
  private Long userId;

  @Column(name = "expires_at")
  private Instant expiresAt;

  @Column(name = "revoked_at")
  private Instant revokedAt;

  @Column(name = "created_at")
  private Instant createdAt;

  /** Creates an empty entity for JPA. */
  protected RefreshToken() {}

  /**
   * Creates an active refresh token row.
   *
   * @param id the ID, which is also the jti claim
   * @param userId id of the owner
   * @param expiresAt time of expiry
   * @param createdAt time of issue
   */
  public RefreshToken(UUID id, Long userId, Instant expiresAt, Instant createdAt) {
    this.id = id;
    this.userId = userId;
    this.expiresAt = expiresAt;
    this.createdAt = createdAt;
  }

  public UUID getId() {
    return id;
  }

  public Long getUserId() {
    return userId;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  public Instant getRevokedAt() {
    return revokedAt;
  }

  public void setRevokedAt(Instant revokedAt) {
    this.revokedAt = revokedAt;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
