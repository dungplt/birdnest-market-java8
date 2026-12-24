package com.birdnest.market.order.dto;

import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.listing.dto.QuantityRequest;
import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/**
 * One item of the cart: a product type of a post, with the grams and the add-ons. The product code
 * is text, so an unknown code gives PRD-003 or PRD-001. An add-on that is not sent is on.
 */
public class CartItemRequest {

  @NotNull
  private Long listingId;

  @NotBlank
  @Size(max = ValidationLimits.KEY_MAX)
  private String productCode;

  @NotNull
  @Valid
  private QuantityRequest quantity;

  private Boolean sugar;

  private Boolean driedApple;

  public Long getListingId() {
    return listingId;
  }

  public void setListingId(Long listingId) {
    this.listingId = listingId;
  }

  public String getProductCode() {
    return productCode;
  }

  public void setProductCode(String productCode) {
    this.productCode = productCode;
  }

  public QuantityRequest getQuantity() {
    return quantity;
  }

  public void setQuantity(QuantityRequest quantity) {
    this.quantity = quantity;
  }

  public Boolean getSugar() {
    return sugar;
  }

  public void setSugar(Boolean sugar) {
    this.sugar = sugar;
  }

  public Boolean getDriedApple() {
    return driedApple;
  }

  public void setDriedApple(Boolean driedApple) {
    this.driedApple = driedApple;
  }
}
