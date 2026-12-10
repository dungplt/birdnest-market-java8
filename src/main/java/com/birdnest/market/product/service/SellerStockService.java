package com.birdnest.market.product.service;

import com.birdnest.market.product.dto.StockRequest;
import com.birdnest.market.product.dto.StockResponse;
import java.util.List;

/** Quantity on hand of each seller for each product. */
public interface SellerStockService {

  /**
   * Returns the stock rows of a seller, sorted by product code. A user who is not a seller, or
   * was revoked, gets the rows that exist.
   *
   * @param sellerId the seller ID
   * @return the rows, may be empty
   */
  List<StockResponse> listOwn(Long sellerId);

  /**
   * Replaces the stock of a seller for one product. The seller must have the seller flag.
   *
   * @param sellerId the seller ID
   * @param productCode the product code text
   * @param request the amount and unit
   * @return the row after the change
   */
  StockResponse set(Long sellerId, String productCode, StockRequest request);

  /**
   * Returns the stock rows of any seller. Only an ADMIN may call it.
   *
   * @param userId the user ID
   * @return the rows, may be empty
   */
  List<StockResponse> listOfSeller(Long userId);
}
