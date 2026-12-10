package com.birdnest.market.common;

/** Field lengths and paging limits shared by DTOs, services, and controllers. */
public final class ValidationLimits {

  /** Minimum password length. */
  public static final int PASSWORD_MIN = 8;

  /** Maximum password length. BCrypt reads at most 72 bytes. */
  public static final int PASSWORD_MAX = 72;

  /** Maximum length of a person name. */
  public static final int NAME_MAX = 100;

  /** Maximum length of an address. */
  public static final int ADDRESS_MAX = 255;

  /** Maximum length of a business name. */
  public static final int BUSINESS_NAME_MAX = 150;

  /** Maximum length of a note. */
  public static final int NOTE_MAX = 1000;

  /** Maximum length of a rejection reason. */
  public static final int REASON_MAX = 500;

  /** Exact length of a reset code. */
  public static final int CODE_LENGTH = 6;

  /** First page index. */
  public static final int PAGE_DEFAULT = 0;

  /** Default page size. */
  public static final int PAGE_SIZE_DEFAULT = 20;

  /** Maximum page size. */
  public static final int PAGE_SIZE_MAX = 100;

  private ValidationLimits() {}
}
