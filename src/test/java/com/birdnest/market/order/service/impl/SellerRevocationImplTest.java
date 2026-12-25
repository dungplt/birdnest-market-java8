package com.birdnest.market.order.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.birdnest.market.notification.entity.Notification;
import com.birdnest.market.notification.entity.NotificationType;
import com.birdnest.market.notification.repository.NotificationRepository;
import com.birdnest.market.order.entity.CustomerOrder;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.order.repository.OrderRepository;
import com.birdnest.market.order.service.OrderStock;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** Unit tests of {@link SellerRevocationImpl}. */
class SellerRevocationImplTest {

  private static final long SELLER_ID = 7L;
  private static final long BUYER_ID = 8L;
  private static final int SAVED_ROWS = 3;
  private static final String REASON = "Breaks the rules";

  private final OrderRepository orders = mock(OrderRepository.class);
  private final OrderStock stock = mock(OrderStock.class);
  private final NotificationRepository notifications = mock(NotificationRepository.class);
  private final SellerRevocationImpl revocation = new SellerRevocationImpl(orders, stock,
      notifications, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));

  @Test
  void placedAndConfirmedOrdersAreCancelledAndGiveGramsBack() {
    CustomerOrder placed = order(OrderStatus.PLACED);
    CustomerOrder confirmed = order(OrderStatus.SELLER_CONFIRMED);
    openOrders(Arrays.asList(placed, confirmed));

    revocation.onSellerRevoked(SELLER_ID, REASON);

    assertEquals(OrderStatus.CANCELLED, placed.getStatus());
    assertEquals(OrderStatus.CANCELLED, confirmed.getStatus());
    verify(stock).giveBack(placed);
    verify(stock).giveBack(confirmed);
    assertEquals(Arrays.asList(NotificationType.SELLER_REVOKED,
        NotificationType.ORDER_CANCELLED_SELLER_REVOKED,
        NotificationType.ORDER_CANCELLED_SELLER_REVOKED), savedTypes());
  }

  @Test
  void shippingOrderStaysAndBothSidesAreNotified() {
    CustomerOrder shipping = order(OrderStatus.SHIPPING);
    openOrders(Collections.singletonList(shipping));

    revocation.onSellerRevoked(SELLER_ID, REASON);

    assertEquals(OrderStatus.SHIPPING, shipping.getStatus());
    verify(stock, never()).giveBack(any());
    assertEquals(Arrays.asList(NotificationType.SELLER_REVOKED,
        NotificationType.ORDER_SHIPPING_SELLER_REVOKED,
        NotificationType.SELLER_REVOKED_DELIVER_ORDER), savedTypes());
  }

  private void openOrders(List<CustomerOrder> found) {
    when(orders.findBySellerIdAndStatusIn(eq(SELLER_ID), anyCollection())).thenReturn(found);
  }

  private List<NotificationType> savedTypes() {
    ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
    verify(notifications, times(SAVED_ROWS)).save(saved.capture());
    return saved.getAllValues().stream().map(Notification::getType).collect(Collectors.toList());
  }

  private static CustomerOrder order(OrderStatus status) {
    CustomerOrder order = new CustomerOrder();
    order.setSellerId(SELLER_ID);
    order.setBuyerId(BUYER_ID);
    order.setStatus(status);
    return order;
  }
}
