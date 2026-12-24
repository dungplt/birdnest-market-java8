package com.birdnest.market.order.entity;

import com.birdnest.market.product.entity.ProductCode;
import java.io.Serializable;
import java.util.Objects;

/** The key of an order line: the order, the post, and the product type. */
public class OrderLineId implements Serializable {

  private static final long serialVersionUID = 1L;

  private Long customerOrder;
  private Long listingId;
  private ProductCode productCode;

  /** Creates an empty key for JPA. */
  public OrderLineId() {}

  /**
   * Creates the key.
   *
   * @param customerOrder the order ID
   * @param listingId the post ID
   * @param productCode the product type
   */
  public OrderLineId(Long customerOrder, Long listingId, ProductCode productCode) {
    this.customerOrder = customerOrder;
    this.listingId = listingId;
    this.productCode = productCode;
  }

  @Override
  public boolean equals(Object other) {
    if (!(other instanceof OrderLineId)) {
      return false;
    }
    OrderLineId key = (OrderLineId) other;
    return Objects.equals(customerOrder, key.customerOrder)
        && Objects.equals(listingId, key.listingId) && productCode == key.productCode;
  }

  @Override
  public int hashCode() {
    return Objects.hash(customerOrder, listingId, productCode);
  }
}
