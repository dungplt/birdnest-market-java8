package com.birdnest.market.order.repository;

import com.birdnest.market.order.entity.OrderLine;
import com.birdnest.market.order.entity.OrderLineId;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.product.entity.ProductCode;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Data access for {@link OrderLine}. */
public interface OrderLineRepository extends JpaRepository<OrderLine, OrderLineId> {

  /**
   * Adds up the grams of one product type on the open orders of a seller. An open order holds
   * its grams, so they count as committed stock.
   *
   * @param sellerId the seller ID
   * @param productCode the product type
   * @return the grams, 0 when there are none
   */
  default long sumOpenGrams(Long sellerId, ProductCode productCode) {
    List<OrderStatus> open = Arrays.stream(OrderStatus.values())
        .filter(OrderStatus::isOpen)
        .collect(Collectors.toList());
    return sumGramsInStatuses(sellerId, productCode, open);
  }

  /**
   * Adds up the grams of one product type on the orders of a seller that have one of the given
   * statuses. Use {@link #sumOpenGrams(Long, ProductCode)} for the open orders.
   *
   * @param sellerId the seller ID
   * @param productCode the product type
   * @param statuses the statuses to count, not empty
   * @return the grams, 0 when there are none
   */
  @Query("select coalesce(sum(l.grams), 0) from OrderLine l "
      + "where l.customerOrder.sellerId = :sellerId and l.productCode = :productCode "
      + "and l.customerOrder.status in :statuses")
  long sumGramsInStatuses(@Param("sellerId") Long sellerId,
      @Param("productCode") ProductCode productCode,
      @Param("statuses") Collection<OrderStatus> statuses);
}
