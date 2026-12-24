package com.birdnest.market.order.service;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.listing.dto.SellerResponse;
import com.birdnest.market.listing.service.ListingViews;
import com.birdnest.market.order.dto.OrderResponse;
import com.birdnest.market.order.entity.CustomerOrder;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Builds the API format of orders. The names and the seller blocks are read in batch, with a fixed
 * number of queries for a page. The lines are read lazily, so the caller runs this in a
 * transaction.
 */
@Component
public class OrderViews {

  private final ListingViews listingViews;
  private final AppUserRepository users;

  /**
   * Creates the helper.
   *
   * @param listingViews builds the seller block of a post
   * @param users data access for users, to read the buyer and the seller
   */
  public OrderViews(ListingViews listingViews, AppUserRepository users) {
    this.listingViews = listingViews;
    this.users = users;
  }

  /**
   * Builds the response of one order.
   *
   * @param order the order, with its lines
   * @return the response
   */
  public OrderResponse view(CustomerOrder order) {
    return views(Collections.singletonList(order)).get(0);
  }

  /**
   * Builds the responses of several orders, in the same order as the input.
   *
   * @param orders the orders, with their lines
   * @return the responses
   */
  public List<OrderResponse> views(Collection<CustomerOrder> orders) {
    if (orders.isEmpty()) {
      return Collections.emptyList();
    }
    List<Long> buyerIds = orders.stream().map(CustomerOrder::getBuyerId).distinct()
        .collect(Collectors.toList());
    List<Long> sellerIds = orders.stream().map(CustomerOrder::getSellerId).distinct()
        .collect(Collectors.toList());
    Map<Long, String> buyerNames = new HashMap<>();
    for (AppUser buyer : users.findAllById(buyerIds)) {
      buyerNames.put(buyer.getId(), buyer.getFullName());
    }
    Map<Long, SellerResponse> sellers = listingViews.sellers(users.findAllById(sellerIds));
    return orders.stream()
        .map(order -> OrderResponse.from(order, sellers.get(order.getSellerId()),
            buyerNames.get(order.getBuyerId())))
        .collect(Collectors.toList());
  }
}
