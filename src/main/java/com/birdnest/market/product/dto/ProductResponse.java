package com.birdnest.market.product.dto;

import com.birdnest.market.product.entity.Product;

/** A product in the API format. */
public class ProductResponse {

  private final String code;
  private final long minPricePer100g;

  /**
   * Creates the response.
   *
   * @param code the product code, for example RAW_NEST
   * @param minPricePer100g the minimum price per 100 g, in whole VND
   */
  public ProductResponse(String code, long minPricePer100g) {
    this.code = code;
    this.minPricePer100g = minPricePer100g;
  }

  /**
   * Converts a product entity to the response format.
   *
   * @param product the product
   * @return the response
   */
  public static ProductResponse from(Product product) {
    return new ProductResponse(product.getCode().name(), product.getMinPricePer100g());
  }

  public String getCode() {
    return code;
  }

  public long getMinPricePer100g() {
    return minPricePer100g;
  }
}
