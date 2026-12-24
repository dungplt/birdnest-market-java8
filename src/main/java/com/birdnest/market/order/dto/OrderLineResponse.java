package com.birdnest.market.order.dto;

import com.birdnest.market.common.Quantities;
import com.birdnest.market.common.QuantityResponse;
import com.birdnest.market.order.entity.OrderLine;

/** One product line of an order in the API format. */
public class OrderLineResponse {

  private final long listingId;
  private final String listingTitle;
  private final String productCode;
  private final long pricePer100g;
  private final QuantityResponse quantity;
  private final boolean sugar;
  private final boolean driedApple;
  private final long lineTotal;

  /**
   * Creates the line.
   *
   * @param line the order line
   */
  private OrderLineResponse(OrderLine line) {
    this.listingId = line.getListingId();
    this.listingTitle = line.getListingTitle();
    this.productCode = line.getProductCode().name();
    this.pricePer100g = line.getPricePer100g();
    this.quantity = Quantities.toResponse(line.getGrams());
    this.sugar = line.isSugar();
    this.driedApple = line.isDriedApple();
    this.lineTotal = line.getLineTotal();
  }

  /**
   * Converts an order line to the response format.
   *
   * @param line the order line
   * @return the response
   */
  public static OrderLineResponse from(OrderLine line) {
    return new OrderLineResponse(line);
  }

  public long getListingId() {
    return listingId;
  }

  public String getListingTitle() {
    return listingTitle;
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
}
