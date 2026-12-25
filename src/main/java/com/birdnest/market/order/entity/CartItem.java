package com.birdnest.market.order.entity;

import com.birdnest.market.product.entity.ProductCode;
import java.time.Instant;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.Id;
import javax.persistence.IdClass;
import javax.persistence.Table;

/**
 * One item of the cart of a buyer: a product type of a post, with the grams and the add-ons. It
 * stores no price and holds no stock. Maps table {@code cart_item}. The post and the buyer are
 * plain IDs, like {@code Listing.sellerId}.
 */
@Entity
@Table(name = "cart_item")
@IdClass(CartItemId.class)
public class CartItem {

  private static final int CODE_LENGTH = 20;

  @Id
  @Column(name = "buyer_id")
  private Long buyerId;

  @Id
  @Column(name = "listing_id")
  private Long listingId;

  @Id
  @Enumerated(EnumType.STRING)
  @Column(name = "product_code", length = CODE_LENGTH)
  private ProductCode productCode;

  @Column(name = "grams")
  private long grams;

  @Column(name = "sugar")
  private boolean sugar;

  @Column(name = "dried_apple")
  private boolean driedApple;

  @Column(name = "created_at")
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;

  /** Creates an empty entity for JPA. */
  public CartItem() {}

  /**
   * Creates a cart item.
   *
   * @param buyerId the buyer ID
   * @param listingId the post ID
   * @param productCode the product type
   * @param grams the grams, 50 or more, in steps of 50
   * @param sugar true when the buyer asks for sugar
   * @param driedApple true when the buyer asks for dried apple
   * @param now the time of the change, used for both timestamps
   */
  public CartItem(Long buyerId, Long listingId, ProductCode productCode, long grams,
      boolean sugar, boolean driedApple, Instant now) {
    this.buyerId = buyerId;
    this.listingId = listingId;
    this.productCode = productCode;
    this.grams = grams;
    this.sugar = sugar;
    this.driedApple = driedApple;
    this.createdAt = now;
    this.updatedAt = now;
  }

  public Long getBuyerId() {
    return buyerId;
  }

  public Long getListingId() {
    return listingId;
  }

  public ProductCode getProductCode() {
    return productCode;
  }

  public long getGrams() {
    return grams;
  }

  public void setGrams(long grams) {
    this.grams = grams;
  }

  public boolean isSugar() {
    return sugar;
  }

  public void setSugar(boolean sugar) {
    this.sugar = sugar;
  }

  public boolean isDriedApple() {
    return driedApple;
  }

  public void setDriedApple(boolean driedApple) {
    this.driedApple = driedApple;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
  }
}
