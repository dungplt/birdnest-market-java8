package com.birdnest.market.auth.service;

import com.birdnest.market.auth.entity.RefreshToken;
import java.util.Optional;
import java.util.UUID;

/** Creates, finds, and revokes refresh tokens. */
public interface RefreshTokenService {

  /**
   * Stores a new refresh token row and returns the signed token.
   *
   * @param userId id of the user
   * @return the refresh token text
   */
  String issue(Long userId);

  /**
   * Finds a refresh token row.
   *
   * @param id the ID, which is the jti claim
   * @return the row, or empty when none has this ID
   */
  Optional<RefreshToken> find(UUID id);

  /**
   * Revokes one refresh token. A token that is already revoked keeps its first revocation time.
   *
   * @param token the row to revoke
   */
  void revoke(RefreshToken token);

  /**
   * Revokes every active refresh token of a user.
   *
   * @param userId id of the user
   */
  void revokeAll(Long userId);
}
