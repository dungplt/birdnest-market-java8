package com.birdnest.market.auth.repository;

import com.birdnest.market.auth.entity.PasswordResetCode;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Data access for {@link PasswordResetCode}. */
public interface PasswordResetCodeRepository extends JpaRepository<PasswordResetCode, Long> {

  /**
   * Finds the codes of a user that are not used yet.
   *
   * @param userId id of the user
   * @return the unused codes
   */
  List<PasswordResetCode> findByUserIdAndUsedAtIsNull(Long userId);

  /**
   * Finds the newest code of a user that is not used yet.
   *
   * @param userId id of the user
   * @return the newest unused code, or empty when none exists
   */
  Optional<PasswordResetCode> findFirstByUserIdAndUsedAtIsNullOrderByIdDesc(Long userId);
}
