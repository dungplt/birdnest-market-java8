package com.birdnest.market.product.dto;

import com.birdnest.market.common.Quantities;
import com.birdnest.market.common.QuantityResponse;
import com.birdnest.market.product.entity.SellerStock;
import java.time.Instant;

/** A seller stock row in the API format. */
public class StockResponse {

  private final String productCode;
  private final QuantityResponse quantity;
  private final Instant updatedAt;

  /**
   * Creates the response.
   *
   * @param productCode the product code
   * @param quantity the quantity on hand
   * @param updatedAt the time of the last change
   */
  public StockResponse(String productCode, QuantityResponse quantity, Instant updatedAt) {
    this.productCode = productCode;
    this.quantity = quantity;
    this.updatedAt = updatedAt;
  }

  /**
   * Converts a stock entity to the response format.
   *
   * @param row the stock row
   * @return the response
   */
  public static StockResponse from(SellerStock row) {
    return new StockResponse(row.getProductCode().name(),
        Quantities.toResponse(row.getGrams()), row.getUpdatedAt());
  }

  public String getProductCode() {
    return productCode;
  }

  public QuantityResponse getQuantity() {
    return quantity;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
