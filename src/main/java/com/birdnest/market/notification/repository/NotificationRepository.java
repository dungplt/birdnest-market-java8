package com.birdnest.market.notification.repository;

import com.birdnest.market.notification.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Data access for {@link Notification}. */
public interface NotificationRepository extends JpaRepository<Notification, Long> {

  /**
   * Returns one page of the notifications of a user, newest first.
   *
   * @param userId the user ID
   * @param pageable the page number and the page size
   * @return the notifications of one page
   */
  @Query(value = "select n from Notification n where n.userId = :userId "
      + "order by n.createdAt desc, n.id desc",
      countQuery = "select count(n) from Notification n where n.userId = :userId")
  Page<Notification> findOwnPage(@Param("userId") Long userId, Pageable pageable);
}
