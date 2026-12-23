package com.birdnest.market.listing.dto;

import com.birdnest.market.common.QuantityUnit;
import java.math.BigDecimal;
import javax.validation.constraints.NotNull;

/** A quantity of one line: an amount and its unit. The unit is KG or G. */
public class QuantityRequest {

  @NotNull
  private BigDecimal amount;

  @NotNull
  private QuantityUnit unit;

  public BigDecimal getAmount() {
    return amount;
  }

  public void setAmount(BigDecimal amount) {
    this.amount = amount;
  }

  public QuantityUnit getUnit() {
    return unit;
  }

  public void setUnit(QuantityUnit unit) {
    this.unit = unit;
  }
}
