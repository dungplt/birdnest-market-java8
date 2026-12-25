package com.birdnest.market.account.repository;

import com.birdnest.market.account.entity.SellerRequest;
import com.birdnest.market.account.entity.SellerRequestStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Data access for {@link SellerRequest}. */
public interface SellerRequestRepository extends JpaRepository<SellerRequest, Long> {

  /**
   * Tells whether a user has a request with the given status.
   *
   * @param userId id of the user
   * @param status status to look for
   * @return true when such a request exists
   */
  boolean existsByUserIdAndStatus(Long userId, SellerRequestStatus status);

  /**
   * Finds the newest request of a user.
   *
   * @param userId id of the user
   * @return the newest request, or empty when the user has none
   */
  Optional<SellerRequest> findFirstByUserIdOrderByIdDesc(Long userId);

  /**
   * Finds requests by status, one page at a time.
   *
   * @param status status to look for
   * @param pageable page number and size
   * @return the requests of one page
   */
  Page<SellerRequest> findByStatus(SellerRequestStatus status, Pageable pageable);
}
