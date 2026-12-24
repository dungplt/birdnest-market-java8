package com.birdnest.market.order.entity;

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
 * One product line of an order, with the post, the price, and the grams copied at the time of the
 * order. Maps table {@code order_line}. The key is the order, the post, and the type, so a type
 * appears once for each post in an order. The back-reference field is {@code customerOrder},
 * because {@code order} is a JPQL keyword.
 */
@Entity
@Table(name = "order_line")
@IdClass(OrderLineId.class)
public class OrderLine {

  private static final int CODE_LENGTH = 20;
  private static final int TITLE_LENGTH = 150;

  @Id
  @ManyToOne
  @JoinColumn(name = "order_id")
  private CustomerOrder customerOrder;

  @Id
  @Column(name = "listing_id")
  private Long listingId;

  @Column(name = "listing_title", length = TITLE_LENGTH)
  private String listingTitle;

  @Id
  @Enumerated(EnumType.STRING)
  @Column(name = "product_code", length = CODE_LENGTH)
  private ProductCode productCode;

  @Column(name = "price_per_100g")
  private long pricePer100g;

  @Column(name = "grams")
  private long grams;

  @Column(name = "sugar")
  private boolean sugar;

  @Column(name = "dried_apple")
  private boolean driedApple;

  @Column(name = "line_total")
  private long lineTotal;

  /** Creates an empty entity for JPA. */
  public OrderLine() {}

  /**
   * Creates a line that is not yet attached to an order.
   *
   * @param listingId the post ID
   * @param listingTitle the title of the post at the time of the order
   * @param productCode the product type
   * @param pricePer100g the price per 100 g at the time of the order, in whole VND
   * @param grams the ordered grams
   * @param sugar true when the buyer asks for sugar
   * @param driedApple true when the buyer asks for dried apple
   * @param lineTotal the line total, in whole VND
   */
  public OrderLine(Long listingId, String listingTitle, ProductCode productCode,
      long pricePer100g, long grams, boolean sugar, boolean driedApple, long lineTotal) {
    this.listingId = listingId;
    this.listingTitle = listingTitle;
    this.productCode = productCode;
    this.pricePer100g = pricePer100g;
    this.grams = grams;
    this.sugar = sugar;
    this.driedApple = driedApple;
    this.lineTotal = lineTotal;
  }

  public void setCustomerOrder(CustomerOrder customerOrder) {
    this.customerOrder = customerOrder;
  }

  public Long getListingId() {
    return listingId;
  }

  public String getListingTitle() {
    return listingTitle;
  }

  public ProductCode getProductCode() {
    return productCode;
  }

  public long getPricePer100g() {
    return pricePer100g;
  }

  public long getGrams() {
    return grams;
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
