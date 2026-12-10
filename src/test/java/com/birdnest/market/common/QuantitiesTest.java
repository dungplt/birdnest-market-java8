package com.birdnest.market.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Unit tests of the quantity conversion and the quantity text. */
class QuantitiesTest {

  private static final long GRAMS_FIFTY = 50L;
  private static final long GRAMS_ONE_KG = 1000L;
  private static final long GRAMS_ONE_KG_FIFTY = 1050L;
  private static final long GRAMS_MAX = 1000000L;

  @Test
  void kgAmountConvertsToGrams() {
    assertEquals(GRAMS_ONE_KG_FIFTY, Quantities.toGrams(new BigDecimal("1.05"), QuantityUnit.KG));
  }

  @Test
  void gramAmountIsGrams() {
    assertEquals(GRAMS_FIFTY, Quantities.toGrams(new BigDecimal("50"), QuantityUnit.G));
  }

  @Test
  void zeroIsAccepted() {
    assertEquals(0L, Quantities.toGrams(new BigDecimal("0"), QuantityUnit.G));
  }

  @Test
  void maximumIsAccepted() {
    assertEquals(GRAMS_MAX, Quantities.toGrams(new BigDecimal("1000"), QuantityUnit.KG));
    assertEquals(GRAMS_MAX, Quantities.toGrams(new BigDecimal("1000000"), QuantityUnit.G));
  }

  @Test
  void fiftyGramKgAmountIsAccepted() {
    assertEquals(GRAMS_FIFTY, Quantities.toGrams(new BigDecimal("0.05"), QuantityUnit.KG));
  }

  @Test
  void fractionOfGramIsRejected() {
    assertRejected(ErrorCode.QUANTITY_INVALID, "0.5", QuantityUnit.G);
  }

  @Test
  void gramsNotMultipleOfFiftyAreRejected() {
    assertRejected(ErrorCode.QUANTITY_INVALID, "75", QuantityUnit.G);
  }

  @Test
  void gramsAboveMaximumAreRejected() {
    assertRejected(ErrorCode.QUANTITY_INVALID, "1000050", QuantityUnit.G);
    assertRejected(ErrorCode.QUANTITY_INVALID, "1000.05", QuantityUnit.KG);
  }

  @Test
  void negativeAmountIsRejected() {
    assertRejected(ErrorCode.QUANTITY_INVALID, "-50", QuantityUnit.G);
  }

  @Test
  void tooManyIntegerDigitsIsValidationFailure() {
    assertRejected(ErrorCode.VALIDATION_FAILED, "10000000", QuantityUnit.G);
  }

  @Test
  void tooManyFractionDigitsIsValidationFailure() {
    assertRejected(ErrorCode.VALIDATION_FAILED, "1.0001", QuantityUnit.KG);
  }

  @Test
  void kgTextOmitsGramPartWhenZero() {
    assertEquals("1 kg", Quantities.toResponse(GRAMS_ONE_KG).getText());
  }

  @Test
  void gramTextOmitsKgPartWhenZero() {
    assertEquals("50 g", Quantities.toResponse(GRAMS_FIFTY).getText());
  }

  @Test
  void zeroTextIsZeroGrams() {
    assertEquals("0 g", Quantities.toResponse(0L).getText());
  }

  @Test
  void kgAndGramTextShowsBothParts() {
    assertEquals("1 kg 50 g", Quantities.toResponse(GRAMS_ONE_KG_FIFTY).getText());
  }

  @Test
  void responseSplitsKgAndGrams() {
    QuantityResponse response = Quantities.toResponse(GRAMS_ONE_KG_FIFTY);

    assertEquals(GRAMS_ONE_KG_FIFTY, response.getGrams());
    assertEquals(1L, response.getKg());
    assertEquals(GRAMS_FIFTY, response.getG());
  }

  private static void assertRejected(ErrorCode expected, String amount, QuantityUnit unit) {
    BusinessException error = assertThrows(BusinessException.class,
        () -> Quantities.toGrams(new BigDecimal(amount), unit));
    assertEquals(expected, error.getErrorCode());
  }
}
