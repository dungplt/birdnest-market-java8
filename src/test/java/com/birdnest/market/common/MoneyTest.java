package com.birdnest.market.common;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Unit tests of the line total. */
class MoneyTest {

  private static final long PRICE_PER_100G = 1800000L;
  private static final long EVEN_PRICE = 2000L;
  private static final long ODD_PRICE = 2001L;
  private static final long ONE_HUNDRED_GRAMS = 100L;
  private static final long FIFTY_GRAMS = 50L;
  private static final long FORTY_NINE_GRAMS = 49L;
  private static final long ONE_VND = 1L;
  private static final long EVEN_TOTAL = 1000L;
  private static final long ODD_TOTAL = 1001L;
  private static final long NO_MONEY = 0L;

  @Test
  void lineTotalOfOneHundredGramsIsThePrice() {
    assertEquals(PRICE_PER_100G, Money.lineTotal(PRICE_PER_100G, ONE_HUNDRED_GRAMS));
  }

  @Test
  void lineTotalOfFiftyGramsOfEvenPriceIsExact() {
    assertEquals(EVEN_TOTAL, Money.lineTotal(EVEN_PRICE, FIFTY_GRAMS));
  }

  @Test
  void lineTotalOfFiftyGramsOfOddPriceRoundsUp() {
    assertEquals(ODD_TOTAL, Money.lineTotal(ODD_PRICE, FIFTY_GRAMS));
  }

  @Test
  void lineTotalBelowHalfRoundsDown() {
    assertEquals(NO_MONEY, Money.lineTotal(ONE_VND, FORTY_NINE_GRAMS));
  }
}
