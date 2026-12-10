package com.birdnest.market.auth.repository;

import com.birdnest.market.auth.entity.RefreshToken;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Data access for {@link RefreshToken}. */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

  /**
   * Finds the refresh tokens of a user that are not revoked.
   *
   * @param userId id of the user
   * @return the active refresh tokens
   */
  List<RefreshToken> findByUserIdAndRevokedAtIsNull(Long userId);
}
