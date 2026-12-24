package com.birdnest.market.order.repository;

import com.birdnest.market.order.entity.CustomerOrder;
import com.birdnest.market.order.entity.OrderStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import javax.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Data access for {@link CustomerOrder}. */
public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {

  /**
   * Finds the seller of an order without loading the order.
   *
   * @param id the order ID
   * @return the seller ID, or empty when no order has this ID
   */
  @Query("select o.sellerId from CustomerOrder o where o.id = :id")
  Optional<Long> findSellerIdById(@Param("id") Long id);

  /**
   * Locks the order row until the end of the transaction, and loads the order with its lines. The
   * join is an inner join, because every order has at least one line. Postgres does not allow
   * FOR UPDATE on the nullable side of an outer join, and it does not allow DISTINCT with FOR
   * UPDATE. So the join is not an outer join and the result is not distinct.
   *
   * @param id the order ID
   * @return the order, or empty when no order has this ID
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select o from CustomerOrder o join fetch o.lines where o.id = :id")
  Optional<CustomerOrder> findByIdForUpdate(@Param("id") Long id);

  /**
   * Returns one page of the orders of a buyer, newest first, with an optional status filter.
   *
   * @param buyerId the buyer ID
   * @param status the status to keep, or null for all statuses
   * @param pageable the page number and the page size
   * @return the orders of one page
   */
  @Query(value = "select o from CustomerOrder o where o.buyerId = :buyerId "
      + "and (:status is null or o.status = :status) order by o.createdAt desc, o.id desc",
      countQuery = "select count(o) from CustomerOrder o where o.buyerId = :buyerId "
      + "and (:status is null or o.status = :status)")
  Page<CustomerOrder> findBuyerPage(@Param("buyerId") Long buyerId,
      @Param("status") OrderStatus status, Pageable pageable);

  /**
   * Returns one page of the orders of the posts of a seller, newest first, with an optional
   * status filter.
   *
   * @param sellerId the seller ID
   * @param status the status to keep, or null for all statuses
   * @param pageable the page number and the page size
   * @return the orders of one page
   */
  @Query(value = "select o from CustomerOrder o where o.sellerId = :sellerId "
      + "and (:status is null or o.status = :status) order by o.createdAt desc, o.id desc",
      countQuery = "select count(o) from CustomerOrder o where o.sellerId = :sellerId "
      + "and (:status is null or o.status = :status)")
  Page<CustomerOrder> findSellerPage(@Param("sellerId") Long sellerId,
      @Param("status") OrderStatus status, Pageable pageable);

  /**
   * Returns the orders of a seller that have one of the given statuses. The revoke calls it.
   *
   * @param sellerId the seller ID
   * @param statuses the statuses to keep
   * @return the orders, with no particular order
   */
  List<CustomerOrder> findBySellerIdAndStatusIn(Long sellerId, Collection<OrderStatus> statuses);

  /**
   * Returns the IDs of the orders with one status that were created before a time. The expiry
   * job calls it with PLACED.
   *
   * @param status the status to look for
   * @param before the orders created before this time
   * @return the order IDs, oldest first
   */
  @Query("select o.id from CustomerOrder o where o.status = :status and o.createdAt < :before "
      + "order by o.createdAt, o.id")
  List<Long> findIdsByStatusCreatedBefore(@Param("status") OrderStatus status,
      @Param("before") Instant before);
}
