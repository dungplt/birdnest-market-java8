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

  /** Maximum length of a product code or a setting key. */
  public static final int KEY_MAX = 50;

  /** Exact length of a reset code. */
  public static final int CODE_LENGTH = 6;

  /** Maximum length of a search text. */
  public static final int SEARCH_MAX = 100;

  /** First page index. */
  public static final int PAGE_DEFAULT = 0;

  /** Default page size. */
  public static final int PAGE_SIZE_DEFAULT = 20;

  /** Maximum page size. */
  public static final int PAGE_SIZE_MAX = 100;

  /** Maximum stock of a seller, in grams (1,000 kg). */
  public static final long STOCK_GRAMS_MAX = 1_000_000L;

  /** Step of a quantity, in grams. */
  public static final long STOCK_STEP_GRAMS = 50L;

  /** Maximum price per 100 g, in whole VND. */
  public static final long PRICE_PER_100G_MAX = 100_000_000L;

  /** Maximum value of a day setting. */
  public static final int SETTING_DAYS_MAX = 365;

  /** Maximum integer digits of an amount in a quantity request. */
  public static final int AMOUNT_INTEGER_DIGITS_MAX = 7;

  /** Maximum fraction digits of an amount in a quantity request. */
  public static final int AMOUNT_FRACTION_DIGITS_MAX = 3;

  /** Maximum length of a post title. */
  public static final int TITLE_MAX = 150;

  /** Maximum length of a post description. */
  public static final int DESCRIPTION_MAX = 2000;

  /** Maximum number of product lines in one post. A post has one product. */
  public static final int LISTING_LINES_MAX = 1;

  /** Maximum length of a trip link of a shipped order. */
  public static final int TRIP_LINK_MAX = 500;

  /** Maximum number of photos of one post. */
  public static final int LISTING_PHOTOS_MAX = 5;

  /** Maximum length of a tag code. */
  public static final int TAG_CODE_MAX = 50;

  /** Maximum length of a tag name. */
  public static final int TAG_NAME_MAX = 50;

  /** Maximum number of tags in a post request. */
  public static final int LISTING_TAGS_MAX = 3;

  /** Maximum number of special tags of one post. */
  public static final int SPECIAL_TAGS_MAX = 10;

  /** Maximum priority of a post. */
  public static final int PRIORITY_MAX = 100;

  /** Maximum days from now to the end of a priority, or to a date of a tag or of a tag row. */
  public static final int PROMOTION_DAYS_MAX = 3650;

  private ValidationLimits() {}
}
