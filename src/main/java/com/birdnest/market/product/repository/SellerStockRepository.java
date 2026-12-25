package com.birdnest.market.product.repository;

import com.birdnest.market.product.entity.SellerStock;
import com.birdnest.market.product.entity.SellerStockId;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Data access for {@link SellerStock}. */
public interface SellerStockRepository extends JpaRepository<SellerStock, SellerStockId> {

  /**
   * Returns the stock rows of one seller, sorted by product code.
   *
   * @param sellerId the seller ID
   * @return the rows, may be empty
   */
  List<SellerStock> findBySellerIdOrderByProductCodeAsc(Long sellerId);

  /**
   * Inserts the stock row, or replaces the grams and time of the row that exists. One statement,
   * so two first writes at the same time do not fail on the key.
   *
   * @param sellerId the seller ID
   * @param productCode the product code name
   * @param grams the grams on hand
   * @param updatedAt the time of the change
   * @return the number of rows written
   */
  @Modifying(clearAutomatically = true)
  @Query(value = "INSERT INTO seller_stock (seller_id, product_code, grams, updated_at) "
      + "VALUES (:sellerId, :productCode, :grams, :updatedAt) "
      + "ON CONFLICT (seller_id, product_code) DO UPDATE "
      + "SET grams = EXCLUDED.grams, updated_at = EXCLUDED.updated_at",
      nativeQuery = true)
  int upsert(@Param("sellerId") Long sellerId, @Param("productCode") String productCode,
      @Param("grams") long grams, @Param("updatedAt") Instant updatedAt);

  /**
   * Lowers the grams of a stock row, only when the row holds at least that many grams. One
   * statement, so no other write can come between the check and the change. It does not clear the
   * persistence context.
   *
   * @param sellerId the seller ID
   * @param productCode the product code name
   * @param grams the grams to take off
   * @param updatedAt the time of the change
   * @return 1 when the row was lowered, 0 when the row is missing or holds fewer grams
   */
  @Modifying(flushAutomatically = true)
  @Query(value = "UPDATE seller_stock SET grams = grams - :grams, updated_at = :updatedAt "
      + "WHERE seller_id = :sellerId AND product_code = :productCode AND grams >= :grams",
      nativeQuery = true)
  int decrease(@Param("sellerId") Long sellerId, @Param("productCode") String productCode,
      @Param("grams") long grams, @Param("updatedAt") Instant updatedAt);
}
