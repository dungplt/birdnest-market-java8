package com.birdnest.market.account.repository;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.Role;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Data access for {@link AppUser}. */
public interface AppUserRepository extends JpaRepository<AppUser, Long> {

  /**
   * Finds a user by the stored phone number.
   *
   * @param phone phone in the {@code +84} form
   * @return the user, or empty when no user has this phone
   */
  Optional<AppUser> findByPhone(String phone);

  /**
   * Tells whether any user has the given role.
   *
   * @param role role to look for
   * @return true when at least one user has the role
   */
  boolean existsByRole(Role role);
}
