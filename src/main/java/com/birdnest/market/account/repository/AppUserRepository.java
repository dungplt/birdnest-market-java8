package com.birdnest.market.account.repository;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.Role;
import java.util.Optional;
import javax.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Data access for {@link AppUser}. */
public interface AppUserRepository extends JpaRepository<AppUser, Long> {

  /**
   * Locks the user row until the end of the transaction. Every write that can break the stock
   * rule of a seller calls it first, so two writes of one seller run one after the other.
   *
   * @param id the user ID
   * @return the locked user, or empty when no user has this ID
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select u from AppUser u where u.id = :id")
  Optional<AppUser> lockById(@Param("id") Long id);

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
