package com.birdnest.market.common;

import java.util.regex.Pattern;

/** Checks and normalizes Vietnamese mobile phone numbers to the +84 form. */
public final class PhoneNumbers {

  private static final Pattern PATTERN = Pattern.compile("^(0|\\+84)[35789][0-9]{8}$");
  private static final String COUNTRY_PREFIX = "+84";
  private static final int NATIONAL_LENGTH = 9;

  private PhoneNumbers() {}

  /**
   * Tells whether the phone has a Vietnamese mobile form.
   *
   * @param phone the phone in the 0 or +84 form, may be null
   * @return true when the phone matches the mobile pattern
   */
  public static boolean isValid(String phone) {
    return phone != null && PATTERN.matcher(phone).matches();
  }

  /**
   * Returns the phone in the +84 form, for example +84912345678.
   *
   * @param phone the phone in the 0 or +84 form
   * @return the phone with the +84 prefix
   * @throws IllegalArgumentException when the phone is not a mobile number
   */
  public static String normalize(String phone) {
    if (!isValid(phone)) {
      throw new IllegalArgumentException("Phone is not a Vietnamese mobile number.");
    }
    return COUNTRY_PREFIX + phone.substring(phone.length() - NATIONAL_LENGTH);
  }
}
