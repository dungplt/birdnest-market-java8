package com.birdnest.market.listing.entity;

import com.birdnest.market.product.entity.ProductCode;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.Id;
import javax.persistence.IdClass;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;

/**
 * One product line of a post: the type, the price per 100 g, and the grams. Maps table
 * {@code listing_line}. The key is the post and the type, so a type appears once in a post.
 */
@Entity
@Table(name = "listing_line")
@IdClass(ListingLineId.class)
public class ListingLine {

  private static final int CODE_LENGTH = 20;

  @Id
  @ManyToOne
  @JoinColumn(name = "listing_id")
  private Listing listing;

  @Id
  @Enumerated(EnumType.STRING)
  @Column(name = "product_code", length = CODE_LENGTH)
  private ProductCode productCode;

  @Column(name = "price_per_100g")
  private long pricePer100g;

  @Column(name = "grams")
  private long grams;

  /** Creates an empty entity for JPA. */
  public ListingLine() {}

  /**
   * Creates a line that is not yet attached to a post.
   *
   * @param productCode the product type
   * @param pricePer100g the price per 100 g, in whole VND
   * @param grams the grams on the post
   */
  public ListingLine(ProductCode productCode, long pricePer100g, long grams) {
    this.productCode = productCode;
    this.pricePer100g = pricePer100g;
    this.grams = grams;
  }

  public void setListing(Listing listing) {
    this.listing = listing;
  }

  public ProductCode getProductCode() {
    return productCode;
  }

  public long getPricePer100g() {
    return pricePer100g;
  }

  public void setPricePer100g(long pricePer100g) {
    this.pricePer100g = pricePer100g;
  }

  public long getGrams() {
    return grams;
  }

  public void setGrams(long grams) {
    this.grams = grams;
  }
}
