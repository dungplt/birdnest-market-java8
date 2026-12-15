package com.birdnest.market.listing.repository;

import com.birdnest.market.listing.entity.ListingLine;
import com.birdnest.market.listing.entity.ListingLineId;
import com.birdnest.market.product.entity.ProductCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Data access for {@link ListingLine}. */
public interface ListingLineRepository extends JpaRepository<ListingLine, ListingLineId> {

  /**
   * Adds up the grams of one product type on the switched-on posts of a seller.
   *
   * @param sellerId the seller ID
   * @param productCode the product type
   * @return the grams, 0 when there is none
   */
  @Query("select coalesce(sum(l.grams), 0) from ListingLine l "
      + "where l.listing.sellerId = :sellerId and l.productCode = :productCode "
      + "and l.listing.active = true")
  long sumActiveGrams(@Param("sellerId") Long sellerId,
      @Param("productCode") ProductCode productCode);
}
