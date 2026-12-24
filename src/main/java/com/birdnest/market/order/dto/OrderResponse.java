package com.birdnest.market.order.dto;

import com.birdnest.market.listing.dto.SellerResponse;
import com.birdnest.market.order.entity.CustomerOrder;
import com.birdnest.market.order.entity.OrderLine;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * An order in the API format, with its lines and its seller block. The lines name their posts.
 * The delivery address and the phone are those of the buyer. The trip link is null until the
 * order is shipped.
 */
public class OrderResponse {

  private final long id;
  private final String status;
  private final String paymentMethod;
  private final SellerResponse seller;
  private final List<OrderLineResponse> lines;
  private final long totalAmount;
  private final String deliveryAddress;
  private final String phone;
  private final String tripLink;
  private final String buyerName;
  private final Instant createdAt;
  private final Instant updatedAt;

  /**
   * Creates the response from the order.
   *
   * @param order the order, with its lines
   * @param seller the seller block
   * @param buyerName the full name of the buyer
   */
  private OrderResponse(CustomerOrder order, SellerResponse seller, String buyerName) {
    this.id = order.getId();
    this.status = order.getStatus().name();
    this.paymentMethod = order.getPaymentMethod();
    this.seller = seller;
    this.lines = order.getLines().stream()
        .sorted(Comparator.comparing(OrderLine::getListingId)
            .thenComparing(OrderLine::getProductCode))
        .map(OrderLineResponse::from)
        .collect(Collectors.toList());
    this.totalAmount = order.getTotalAmount();
    this.deliveryAddress = order.getDeliveryAddress();
    this.phone = order.getPhone();
    this.tripLink = order.getTripLink();
    this.buyerName = buyerName;
    this.createdAt = order.getCreatedAt();
    this.updatedAt = order.getUpdatedAt();
  }

  /**
   * Converts an order to the response format.
   *
   * @param order the order, with its lines
   * @param seller the seller block
   * @param buyerName the full name of the buyer
   * @return the response
   */
  public static OrderResponse from(CustomerOrder order, SellerResponse seller, String buyerName) {
    return new OrderResponse(order, seller, buyerName);
  }

  public long getId() {
    return id;
  }

  public String getStatus() {
    return status;
  }

  public String getPaymentMethod() {
    return paymentMethod;
  }

  public SellerResponse getSeller() {
    return seller;
  }

  public List<OrderLineResponse> getLines() {
    return lines;
  }

  public long getTotalAmount() {
    return totalAmount;
  }

  public String getDeliveryAddress() {
    return deliveryAddress;
  }

  public String getPhone() {
    return phone;
  }

  public String getTripLink() {
    return tripLink;
  }

  public String getBuyerName() {
    return buyerName;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
