package com.birdnest.market.order.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Unit tests of the status changes of an order. */
class OrderStatusTest {

  private static final Set<String> ALLOWED = new HashSet<>(Arrays.asList(
      "PLACED>SELLER_CONFIRMED",
      "PLACED>CANCELLED",
      "PLACED>REJECTED",
      "PLACED>EXPIRED",
      "SELLER_CONFIRMED>SHIPPING",
      "SHIPPING>DELIVERED",
      "DELIVERED>CUSTOMER_CONFIRMED",
      "CUSTOMER_CONFIRMED>COMPLETED"));

  @Test
  void canGoAllowsOnlyTheChangesOfTheStateDiagram() {
    for (OrderStatus from : OrderStatus.values()) {
      for (OrderStatus to : OrderStatus.values()) {
        assertEquals(ALLOWED.contains(from + ">" + to), from.canGo(to), from + " to " + to);
      }
    }
  }

  @Test
  void finishedStatusesCannotChange() {
    for (OrderStatus from : Arrays.asList(OrderStatus.COMPLETED, OrderStatus.CANCELLED,
        OrderStatus.REJECTED, OrderStatus.EXPIRED)) {
      for (OrderStatus to : OrderStatus.values()) {
        assertFalse(from.canGo(to), from + " to " + to);
      }
    }
  }

  @Test
  void isOpenIsTrueOnlyForTheCommittedStatuses() {
    Set<String> open = new HashSet<>(Arrays.asList("PLACED", "SELLER_CONFIRMED", "SHIPPING",
        "DELIVERED", "CUSTOMER_CONFIRMED"));
    for (OrderStatus status : OrderStatus.values()) {
      assertEquals(open.contains(status.name()), status.isOpen(), status.name());
    }
  }
}
