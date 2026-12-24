package com.birdnest.market.order.dto;

import com.birdnest.market.common.QuantityResponse;
import com.birdnest.market.listing.dto.SellerResponse;

/**
 * One item of the cart in the API format. The price is the live price of the post line. When the
 * item is not available, the price and the line total are 0, and availableQuantity is the grams on
 * the post line, or 0 when the post or the line is gone.
 */
public class CartItemResponse {

  private final long listingId;
  private final String listingTitle;
  private final SellerResponse seller;
  private final String productCode;
  private final long pricePer100g;
  private final QuantityResponse quantity;
  private final boolean sugar;
  private final boolean driedApple;
  private final long lineTotal;
  private final boolean available;
  private final long availableQuantity;

  /**
   * Creates the item.
   *
   * @param listingId the post ID
   * @param listingTitle the title of the post
   * @param seller the seller block of the post
   * @param productCode the product type
   * @param pricePer100g the live price per 100 g, or 0
   * @param quantity the grams of the item
   * @param sugar true when the buyer asks for sugar
   * @param driedApple true when the buyer asks for dried apple
   * @param lineTotal the live line total, or 0
   * @param available true when the item can be checked out now
   * @param availableQuantity the grams on the post line, or 0
   */
  public CartItemResponse(long listingId, String listingTitle, SellerResponse seller,
      String productCode, long pricePer100g, QuantityResponse quantity, boolean sugar,
      boolean driedApple, long lineTotal, boolean available, long availableQuantity) {
    this.listingId = listingId;
    this.listingTitle = listingTitle;
    this.seller = seller;
    this.productCode = productCode;
    this.pricePer100g = pricePer100g;
    this.quantity = quantity;
    this.sugar = sugar;
    this.driedApple = driedApple;
    this.lineTotal = lineTotal;
    this.available = available;
    this.availableQuantity = availableQuantity;
  }

  public long getListingId() {
    return listingId;
  }

  public String getListingTitle() {
    return listingTitle;
  }

  public SellerResponse getSeller() {
    return seller;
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

  public boolean isSugar() {
    return sugar;
  }

  public boolean isDriedApple() {
    return driedApple;
  }

  public long getLineTotal() {
    return lineTotal;
  }

  public boolean isAvailable() {
    return available;
  }

  public long getAvailableQuantity() {
    return availableQuantity;
  }
}
