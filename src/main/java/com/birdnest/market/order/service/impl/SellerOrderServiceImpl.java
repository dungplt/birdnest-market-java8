package com.birdnest.market.order.service.impl;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.PageResponse;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.order.dto.OrderResponse;
import com.birdnest.market.order.entity.CustomerOrder;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.order.repository.OrderRepository;
import com.birdnest.market.order.service.OrderLocks;
import com.birdnest.market.order.service.OrderStock;
import com.birdnest.market.order.service.OrderViews;
import com.birdnest.market.order.service.SellerOrderService;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seller side of an order. Each action locks the caller row and checks the seller flag, then
 * locks the order with {@link OrderLocks}, then checks the seller and the status, then writes.
 */
@Service
public class SellerOrderServiceImpl implements SellerOrderService {

  private final OrderRepository orders;
  private final AppUserRepository users;
  private final OrderLocks locks;
  private final OrderStock stock;
  private final OrderViews views;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param orders data access for orders
   * @param users data access for users, to check the seller flag
   * @param locks takes the seller and order locks
   * @param stock moves the held grams back to the post
   * @param views builds the API format of orders
   * @param clock the clock for all times
   */
  public SellerOrderServiceImpl(OrderRepository orders, AppUserRepository users, OrderLocks locks,
      OrderStock stock, OrderViews views, Clock clock) {
    this.orders = orders;
    this.users = users;
    this.locks = locks;
    this.stock = stock;
    this.views = views;
    this.clock = clock;
  }

  /**
   * Returns one page of the orders of the posts of a seller, newest first.
   *
   * @param sellerId the seller ID
   * @param status the status to keep, or null for all statuses
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page of orders
   */
  @Transactional(readOnly = true)
  @Override
  public PageResponse<OrderResponse> listOwn(Long sellerId, OrderStatus status, Integer page,
      Integer size) {
    requireSeller(sellerId);
    Page<CustomerOrder> result = orders.findSellerPage(sellerId, status, pageOf(page, size));
    List<OrderResponse> items = views.views(result.getContent());
    return new PageResponse<>(items, result.getNumber(), result.getSize(),
        result.getTotalElements(), result.getTotalPages());
  }

  /**
   * Confirms a placed order.
   *
   * @param sellerId the seller ID
   * @param orderId the order ID
   * @return the order after the change
   */
  @Transactional
  @Override
  public OrderResponse confirm(Long sellerId, Long orderId) {
    return views.view(changeStatus(sellerId, orderId, OrderStatus.SELLER_CONFIRMED));
  }

  /**
   * Rejects a placed order and gives the held grams back.
   *
   * @param sellerId the seller ID
   * @param orderId the order ID
   * @return the order after the change
   */
  @Transactional
  @Override
  public OrderResponse reject(Long sellerId, Long orderId) {
    CustomerOrder order = changeStatus(sellerId, orderId, OrderStatus.REJECTED);
    stock.giveBack(order);
    return views.view(order);
  }

  /**
   * Ships a confirmed order and stores its trip link.
   *
   * @param sellerId the seller ID
   * @param orderId the order ID
   * @param tripLink the trip link, already checked
   * @return the order after the change
   */
  @Transactional
  @Override
  public OrderResponse ship(Long sellerId, Long orderId, String tripLink) {
    CustomerOrder order = changeStatus(sellerId, orderId, OrderStatus.SHIPPING);
    order.setTripLink(tripLink);
    return views.view(order);
  }

  /**
   * Marks a shipping order as delivered.
   *
   * @param sellerId the seller ID
   * @param orderId the order ID
   * @return the order after the change
   */
  @Transactional
  @Override
  public OrderResponse deliver(Long sellerId, Long orderId) {
    return views.view(changeStatus(sellerId, orderId, OrderStatus.DELIVERED));
  }

  /**
   * Locks the caller row, checks the seller flag, then the order, then the status, and sets the
   * new status. The caller row is the first read of the caller. So a revoke that committed while
   * this request waited for the lock is seen. Without the flag, only a delivery of an order of
   * the caller is allowed.
   */
  private CustomerOrder changeStatus(Long sellerId, Long orderId, OrderStatus to) {
    boolean seller = users.lockById(sellerId).map(AppUser::isSeller).orElse(false);
    boolean ownOrder = sellerId.equals(orders.findSellerIdById(orderId).orElse(null));
    boolean revokedDeliver = to == OrderStatus.DELIVERED && ownOrder;
    if (!seller && !revokedDeliver) {
      throw new BusinessException(ErrorCode.FORBIDDEN);
    }
    if (!ownOrder) {
      throw new BusinessException(ErrorCode.ORDER_NOT_FOUND);
    }
    CustomerOrder order = locks.lockOrder(orderId);
    if (!order.getStatus().canGo(to)) {
      throw new BusinessException(ErrorCode.ORDER_STATUS_INVALID);
    }
    order.setStatus(to);
    order.setUpdatedAt(Instant.now(clock));
    return order;
  }

  private void requireSeller(Long sellerId) {
    users.findById(sellerId).filter(AppUser::isSeller)
        .orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN));
  }

  /** Same rule as the post list: page from 0, size 1 to the maximum. The query sorts the rows. */
  private static PageRequest pageOf(Integer page, Integer size) {
    int pageIndex = page == null ? ValidationLimits.PAGE_DEFAULT : page;
    int pageSize = size == null ? ValidationLimits.PAGE_SIZE_DEFAULT : size;
    if (pageIndex < ValidationLimits.PAGE_DEFAULT || pageSize < 1
        || pageSize > ValidationLimits.PAGE_SIZE_MAX) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }
    return PageRequest.of(pageIndex, pageSize);
  }
}
