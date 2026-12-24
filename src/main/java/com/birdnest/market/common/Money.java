package com.birdnest.market.common;

/** Money of the order lines: the price is per 100 g, and the totals are whole VND. */
public final class Money {

  /** Added before the division, so that the line total rounds half up. */
  private static final long ROUNDING_HALF = 50L;
  /** The price is per 100 g. */
  private static final long GRAMS_PER_PRICE_UNIT = 100L;

  private Money() {}

  /**
   * Computes the total of one line: the price times the grams, divided by 100 g, rounded half up.
   *
   * @param pricePer100g the price per 100 g in VND
   * @param grams the grams of the line
   * @return the line total in VND
   */
  public static long lineTotal(long pricePer100g, long grams) {
    long exact = Math.addExact(Math.multiplyExact(pricePer100g, grams), ROUNDING_HALF);
    return Math.floorDiv(exact, GRAMS_PER_PRICE_UNIT);
  }
}
