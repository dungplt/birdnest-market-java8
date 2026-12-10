package com.birdnest.market.setting.entity;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.ValidationLimits;

/**
 * The platform setting keys. The code is the key text in the table {@code platform_setting}.
 * A key from a request is looked up here, so no request text reaches SQL.
 */
public enum SettingKey {

  /** Days a seller has to confirm an order. */
  ORDER_CONFIRM_TIMEOUT_DAYS("order_confirm_timeout_days", Bounds.DAY_MIN,
      ValidationLimits.SETTING_DAYS_MAX),

  /** Days a pre-order keeps its stock. */
  PREORDER_STOCK_TIMEOUT_DAYS("preorder_stock_timeout_days", Bounds.DAY_MIN,
      ValidationLimits.SETTING_DAYS_MAX),

  /** Percent of the price paid in advance. */
  PRE_PAY_PCT("pre_pay_pct", Bounds.PERCENT_MIN, Bounds.PERCENT_MAX),

  /** Percent of the deposit that goes to the seller. */
  DEPOSIT_SELLER_PCT("deposit_seller_pct", Bounds.PERCENT_MIN, Bounds.PERCENT_MAX),

  /** Percent of the deposit that goes to the platform. */
  DEPOSIT_PLATFORM_PCT("deposit_platform_pct", Bounds.PERCENT_MIN, Bounds.PERCENT_MAX),

  /** Percent of a raw nest lost in cleaning. */
  CLEANING_LOSS_PCT("cleaning_loss_pct", Bounds.PERCENT_MIN, Bounds.PERCENT_MAX);

  private final String code;
  private final int min;
  private final int max;

  SettingKey(String code, int min, int max) {
    this.code = code;
    this.min = min;
    this.max = max;
  }

  /**
   * Finds the key with a code.
   *
   * @param code the key text, for example pre_pay_pct
   * @return the key
   * @throws BusinessException SET-001 when no key has this code
   */
  public static SettingKey ofCode(String code) {
    for (SettingKey key : values()) {
      if (key.code.equals(code)) {
        return key;
      }
    }
    throw new BusinessException(ErrorCode.SETTING_NOT_FOUND);
  }

  /**
   * Returns the key text.
   *
   * @return the code, for example pre_pay_pct
   */
  public String getCode() {
    return code;
  }

  /**
   * Returns the smallest value of the setting.
   *
   * @return the minimum, inclusive
   */
  public int getMin() {
    return min;
  }

  /**
   * Returns the largest value of the setting.
   *
   * @return the maximum, inclusive
   */
  public int getMax() {
    return max;
  }

  /** The limits of the setting values. They are constants, so the enum constants can use them. */
  public static final class Bounds {

    /** Smallest value of a day setting. */
    public static final int DAY_MIN = 1;

    /** Smallest value of a percent setting. */
    public static final int PERCENT_MIN = 0;

    /** Largest value of a percent setting. */
    public static final int PERCENT_MAX = 100;

    /** The two deposit percents add up to this value. */
    public static final int DEPOSIT_TOTAL = 100;

    private Bounds() {}
  }
}
