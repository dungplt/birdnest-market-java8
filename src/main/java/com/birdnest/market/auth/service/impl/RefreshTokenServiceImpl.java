package com.birdnest.market.auth.service.impl;

import com.birdnest.market.auth.config.JwtProperties;
import com.birdnest.market.auth.entity.RefreshToken;
import com.birdnest.market.auth.repository.RefreshTokenRepository;
import com.birdnest.market.auth.service.JwtService;
import com.birdnest.market.auth.service.RefreshTokenService;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creates, finds, and revokes refresh tokens. */
@Service
public class RefreshTokenServiceImpl implements RefreshTokenService {

  private final RefreshTokenRepository repository;
  private final JwtService jwtService;
  private final JwtProperties properties;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param repository data access for the refresh token rows
   * @param jwtService signs the refresh tokens
   * @param properties the refresh token lifetime
   * @param clock the clock for all times
   */
  public RefreshTokenServiceImpl(RefreshTokenRepository repository, JwtService jwtService,
      JwtProperties properties, Clock clock) {
    this.repository = repository;
    this.jwtService = jwtService;
    this.properties = properties;
    this.clock = clock;
  }

  /**
   * Stores a new refresh token row and returns the signed token.
   *
   * @param userId id of the user
   * @return the refresh token text
   */
  @Transactional
  @Override
  public String issue(Long userId) {
    Instant now = Instant.now(clock);
    Instant expiresAt = now.plus(properties.getRefreshTtl());
    UUID id = UUID.randomUUID();
    repository.save(new RefreshToken(id, userId, expiresAt, now));
    return jwtService.createRefreshToken(userId, id, now, expiresAt);
  }

  /**
   * Finds a refresh token row.
   *
   * @param id the ID, which is the jti claim
   * @return the row, or empty when none has this ID
   */
  @Override
  public Optional<RefreshToken> find(UUID id) {
    return repository.findById(id);
  }

  /**
   * Revokes one refresh token. A token that is already revoked keeps its first revocation time.
   *
   * @param token the row to revoke
   */
  @Transactional
  @Override
  public void revoke(RefreshToken token) {
    if (token.getRevokedAt() == null) {
      token.setRevokedAt(Instant.now(clock));
      repository.save(token);
    }
  }

  /**
   * Revokes every active refresh token of a user.
   *
   * @param userId id of the user
   */
  @Transactional
  @Override
  public void revokeAll(Long userId) {
    Instant now = Instant.now(clock);
    for (RefreshToken token : repository.findByUserIdAndRevokedAtIsNull(userId)) {
      token.setRevokedAt(now);
    }
  }
}
