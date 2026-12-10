package com.birdnest.market.product.service;

import com.birdnest.market.product.dto.PriceRequest;
import com.birdnest.market.product.dto.PriceResponse;
import java.util.List;

/** Price per 100 g of each seller for each product. */
public interface SellerPriceService {

  /**
   * Returns the price rows of a seller, sorted by product code. A user who is not a seller, or
   * was revoked, gets the rows that exist.
   *
   * @param sellerId the seller ID
   * @return the rows, may be empty
   */
  List<PriceResponse> listOwn(Long sellerId);

  /**
   * Replaces the price of a seller for one product. The seller must have the seller flag, and the
   * price must be at or above the minimum price of the product.
   *
   * @param sellerId the seller ID
   * @param productCode the product code text
   * @param request the new price
   * @return the row after the change
   */
  PriceResponse set(Long sellerId, String productCode, PriceRequest request);
}
