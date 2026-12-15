package com.birdnest.market.listing.dto;

import com.birdnest.market.common.Quantities;
import com.birdnest.market.common.QuantityResponse;
import com.birdnest.market.listing.entity.ListingLine;

/** One product line of a post in the API format. */
public class LineResponse {

  private final String productCode;
  private final long pricePer100g;
  private final QuantityResponse quantity;
  private final boolean outOfStock;

  /**
   * Creates the line.
   *
   * @param productCode the product type
   * @param pricePer100g the price per 100 g, in whole VND
   * @param quantity the grams on the post
   * @param outOfStock true when the grams are 0
   */
  public LineResponse(String productCode, long pricePer100g, QuantityResponse quantity,
      boolean outOfStock) {
    this.productCode = productCode;
    this.pricePer100g = pricePer100g;
    this.quantity = quantity;
    this.outOfStock = outOfStock;
  }

  /**
   * Converts a line entity to the response format.
   *
   * @param line the line
   * @return the response
   */
  public static LineResponse from(ListingLine line) {
    return new LineResponse(line.getProductCode().name(), line.getPricePer100g(),
        Quantities.toResponse(line.getGrams()), line.getGrams() == 0);
  }

  public String getProductCode() {
    return productCode;
  }

  public long getPricePer100g() {
    return pricePer100g;
  }

  public QuantityResponse getQuantity() {
    return quantity;
  }

  public boolean isOutOfStock() {
    return outOfStock;
  }
}
