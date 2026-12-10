package com.birdnest.market.product.dto;

import com.birdnest.market.product.entity.SellerPrice;
import java.time.Instant;

/** A seller price row in the API format. */
public class PriceResponse {

  private final String productCode;
  private final long pricePer100g;
  private final Instant updatedAt;

  /**
   * Creates the response.
   *
   * @param productCode the product code
   * @param pricePer100g the price per 100 g, in whole VND
   * @param updatedAt the time of the last change
   */
  public PriceResponse(String productCode, long pricePer100g, Instant updatedAt) {
    this.productCode = productCode;
    this.pricePer100g = pricePer100g;
    this.updatedAt = updatedAt;
  }

  /**
   * Converts a price entity to the response format.
   *
   * @param row the price row
   * @return the response
   */
  public static PriceResponse from(SellerPrice row) {
    return new PriceResponse(row.getProductCode().name(), row.getPricePer100g(),
        row.getUpdatedAt());
  }

  public String getProductCode() {
    return productCode;
  }

  public long getPricePer100g() {
    return pricePer100g;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
