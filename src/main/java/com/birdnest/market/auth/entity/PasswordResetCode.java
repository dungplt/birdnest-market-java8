package com.birdnest.market.auth.entity;

import java.time.Instant;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * A reset code for forgot password. Only its BCrypt hash is stored. Maps
 * {@code password_reset_code}.
 */
@Entity
@Table(name = "password_reset_code")
public class PasswordResetCode {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "user_id")
  private Long userId;

  @Column(name = "code_hash")
  private String codeHash;

  @Column(name = "expires_at")
  private Instant expiresAt;

  @Column(name = "attempts")
  private int attempts;

  @Column(name = "used_at")
  private Instant usedAt;

  @Column(name = "created_at")
  private Instant createdAt;

  /** Creates an empty entity for JPA. */
  protected PasswordResetCode() {}

  /**
   * Creates an unused reset code with no failed attempts.
   *
   * @param userId id of the user
   * @param codeHash BCrypt hash of the code
   * @param expiresAt time of expiry
   * @param createdAt time of issue
   */
  public PasswordResetCode(Long userId, String codeHash, Instant expiresAt, Instant createdAt) {
    this.userId = userId;
    this.codeHash = codeHash;
    this.expiresAt = expiresAt;
    this.createdAt = createdAt;
  }

  public Long getId() {
    return id;
  }

  public Long getUserId() {
    return userId;
  }

  public String getCodeHash() {
    return codeHash;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  public int getAttempts() {
    return attempts;
  }

  public void setAttempts(int attempts) {
    this.attempts = attempts;
  }

  public Instant getUsedAt() {
    return usedAt;
  }

  public void setUsedAt(Instant usedAt) {
    this.usedAt = usedAt;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
