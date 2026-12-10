package com.birdnest.market.common;

import java.math.BigDecimal;

/** Converts a quantity request to grams and builds the response of a quantity. */
public final class Quantities {

  private static final long GRAMS_PER_KG = 1000L;

  private Quantities() {}

  /**
   * Converts an amount to grams and checks the result.
   *
   * @param amount the amount; the caller checks that it is not null
   * @param unit the unit of the amount
   * @return the grams, a whole number from 0 to the stock maximum, a multiple of the step
   * @throws BusinessException COM-001 when the amount has too many digits, or PRD-003 when the
   *     grams are not valid
   */
  public static long toGrams(BigDecimal amount, QuantityUnit unit) {
    if ((amount.precision() - amount.scale()) > ValidationLimits.AMOUNT_INTEGER_DIGITS_MAX
        || amount.scale() > ValidationLimits.AMOUNT_FRACTION_DIGITS_MAX) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }
    BigDecimal grams = unit == QuantityUnit.KG
        ? amount.multiply(BigDecimal.valueOf(GRAMS_PER_KG))
        : amount;
    if (grams.signum() < 0
        || grams.remainder(BigDecimal.ONE).signum() != 0
        || grams.compareTo(BigDecimal.valueOf(ValidationLimits.STOCK_GRAMS_MAX)) > 0) {
      throw new BusinessException(ErrorCode.QUANTITY_INVALID);
    }
    long value = grams.longValueExact();
    if (value % ValidationLimits.STOCK_STEP_GRAMS != 0) {
      throw new BusinessException(ErrorCode.QUANTITY_INVALID);
    }
    return value;
  }

  /**
   * Builds the response of a quantity in grams.
   *
   * @param grams the grams, already checked by {@link #toGrams}
   * @return the quantity with the kg part, the g part, and the text
   */
  public static QuantityResponse toResponse(long grams) {
    return new QuantityResponse(grams, grams / GRAMS_PER_KG, grams % GRAMS_PER_KG, text(grams));
  }

  private static String text(long grams) {
    long kg = grams / GRAMS_PER_KG;
    long g = grams % GRAMS_PER_KG;
    if (kg == 0 && g == 0) {
      return "0 g";
    }
    if (kg == 0) {
      return g + " g";
    }
    if (g == 0) {
      return kg + " kg";
    }
    return kg + " kg " + g + " g";
  }
}
