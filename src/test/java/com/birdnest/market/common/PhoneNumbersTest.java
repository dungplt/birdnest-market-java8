package com.birdnest.market.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Unit tests of the Vietnamese mobile phone helper. */
class PhoneNumbersTest {

  private static final String LOCAL_PHONE = "0912345678";
  private static final String INTERNATIONAL_PHONE = "+84912345678";
  private static final String LANDLINE_PHONE = "0212345678";
  private static final String OLD_PREFIX_PHONE = "0112345678";
  private static final String PREFIX_ZERO_FOUR_PHONE = "0412345678";
  private static final String PREFIX_ZERO_SIX_PHONE = "0612345678";
  private static final String SHORT_PHONE = "091234567";
  private static final String LONG_PHONE = "09123456789";
  private static final String SHORT_INTERNATIONAL_PHONE = "+8491234567";

  @Test
  void acceptsLocalAndInternationalForm() {
    assertTrue(PhoneNumbers.isValid(LOCAL_PHONE));
    assertTrue(PhoneNumbers.isValid(INTERNATIONAL_PHONE));
    assertEquals(INTERNATIONAL_PHONE, PhoneNumbers.normalize(LOCAL_PHONE));
    assertEquals(INTERNATIONAL_PHONE, PhoneNumbers.normalize(INTERNATIONAL_PHONE));
  }

  @Test
  void rejectsLandlineAndOldPrefix() {
    for (String phone : new String[] {
        LANDLINE_PHONE, OLD_PREFIX_PHONE, PREFIX_ZERO_FOUR_PHONE, PREFIX_ZERO_SIX_PHONE}) {
      assertFalse(PhoneNumbers.isValid(phone), phone);
      assertThrows(IllegalArgumentException.class, () -> PhoneNumbers.normalize(phone));
    }
  }

  @Test
  void rejectsWrongLength() {
    for (String phone : new String[] {SHORT_PHONE, LONG_PHONE, SHORT_INTERNATIONAL_PHONE}) {
      assertFalse(PhoneNumbers.isValid(phone), phone);
      assertThrows(IllegalArgumentException.class, () -> PhoneNumbers.normalize(phone));
    }
  }
}
