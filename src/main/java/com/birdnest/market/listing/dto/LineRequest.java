package com.birdnest.market.listing.dto;

import com.birdnest.market.common.ValidationLimits;
import java.math.BigDecimal;
import javax.validation.Valid;
import javax.validation.constraints.Digits;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/**
 * One product line of a post. The price is optional: without it the line takes the price of the
 * seller. The product code is text, so an unknown code gives PRD-001.
 */
public class LineRequest {

  private static final int PRICE_INTEGER_DIGITS = 9;

  @NotBlank
  @Size(max = ValidationLimits.KEY_MAX)
  private String productCode;

  @Digits(integer = PRICE_INTEGER_DIGITS, fraction = 0)
  private BigDecimal pricePer100g;

  @NotNull
  @Valid
  private QuantityRequest quantity;

  public String getProductCode() {
    return productCode;
  }

  public void setProductCode(String productCode) {
    this.productCode = productCode;
  }

  public BigDecimal getPricePer100g() {
    return pricePer100g;
  }

  public void setPricePer100g(BigDecimal pricePer100g) {
    this.pricePer100g = pricePer100g;
  }

  public QuantityRequest getQuantity() {
    return quantity;
  }

  public void setQuantity(QuantityRequest quantity) {
    this.quantity = quantity;
  }
}
