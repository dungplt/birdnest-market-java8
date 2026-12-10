package com.birdnest.market.product.repository;

import com.birdnest.market.product.entity.SellerPrice;
import com.birdnest.market.product.entity.SellerPriceId;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Data access for {@link SellerPrice}. */
public interface SellerPriceRepository extends JpaRepository<SellerPrice, SellerPriceId> {

  /**
   * Returns the price rows of one seller, sorted by product code.
   *
   * @param sellerId the seller ID
   * @return the rows, may be empty
   */
  List<SellerPrice> findBySellerIdOrderByProductCodeAsc(Long sellerId);

  /**
   * Inserts the price row, or replaces the price and time of the row that exists. One statement,
   * so two first writes at the same time do not fail on the key.
   *
   * @param sellerId the seller ID
   * @param productCode the product code name
   * @param pricePer100g the price per 100 g, in whole VND
   * @param updatedAt the time of the change
   * @return the number of rows written
   */
  @Modifying(clearAutomatically = true)
  @Query(value = "INSERT INTO seller_price (seller_id, product_code, price_per_100g, updated_at) "
      + "VALUES (:sellerId, :productCode, :pricePer100g, :updatedAt) "
      + "ON CONFLICT (seller_id, product_code) DO UPDATE "
      + "SET price_per_100g = EXCLUDED.price_per_100g, updated_at = EXCLUDED.updated_at",
      nativeQuery = true)
  int upsert(@Param("sellerId") Long sellerId, @Param("productCode") String productCode,
      @Param("pricePer100g") long pricePer100g, @Param("updatedAt") Instant updatedAt);
}
