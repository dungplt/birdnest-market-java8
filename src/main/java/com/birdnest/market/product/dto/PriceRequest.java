package com.birdnest.market.product.dto;

import java.math.BigDecimal;
import javax.validation.constraints.Digits;
import javax.validation.constraints.NotNull;

/** Body of a price change. The price is a whole number of VND, at most nine digits. */
public class PriceRequest {

  private static final int PRICE_INTEGER_DIGITS = 9;

  @NotNull
  @Digits(integer = PRICE_INTEGER_DIGITS, fraction = 0)
  private BigDecimal pricePer100g;

  public BigDecimal getPricePer100g() {
    return pricePer100g;
  }

  public void setPricePer100g(BigDecimal pricePer100g) {
    this.pricePer100g = pricePer100g;
  }
}
