package com.birdnest.market.product.entity;

import java.time.Instant;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.Id;
import javax.persistence.IdClass;
import javax.persistence.Table;

/** Quantity on hand of a seller for one product, in grams. Maps table {@code seller_stock}. */
@Entity
@Table(name = "seller_stock")
@IdClass(SellerStockId.class)
public class SellerStock {

  private static final int CODE_LENGTH = 20;

  @Id
  @Column(name = "seller_id")
  private Long sellerId;

  @Id
  @Enumerated(EnumType.STRING)
  @Column(name = "product_code", length = CODE_LENGTH)
  private ProductCode productCode;

  @Column(name = "grams")
  private long grams;

  @Column(name = "updated_at")
  private Instant updatedAt;

  /** Creates an empty entity for JPA. */
  public SellerStock() {}

  public Long getSellerId() {
    return sellerId;
  }

  public ProductCode getProductCode() {
    return productCode;
  }

  public long getGrams() {
    return grams;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
