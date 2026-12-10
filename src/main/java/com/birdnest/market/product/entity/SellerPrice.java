package com.birdnest.market.product.entity;

import java.time.Instant;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.Id;
import javax.persistence.IdClass;
import javax.persistence.Table;

/** Price per 100 g of a seller for one product, in whole VND. Maps table {@code seller_price}. */
@Entity
@Table(name = "seller_price")
@IdClass(SellerPriceId.class)
public class SellerPrice {

  private static final int CODE_LENGTH = 20;

  @Id
  @Column(name = "seller_id")
  private Long sellerId;

  @Id
  @Enumerated(EnumType.STRING)
  @Column(name = "product_code", length = CODE_LENGTH)
  private ProductCode productCode;

  @Column(name = "price_per_100g")
  private long pricePer100g;

  @Column(name = "updated_at")
  private Instant updatedAt;

  /** Creates an empty entity for JPA. */
  public SellerPrice() {}

  public Long getSellerId() {
    return sellerId;
  }

  public ProductCode getProductCode() {
    return productCode;
  }

  public long getPricePer100g() {
    return pricePer100g;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
