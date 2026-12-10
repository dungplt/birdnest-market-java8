package com.birdnest.market.product.entity;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;

/** The nest products. The code is the primary key of the product table. */
public enum ProductCode {

  /** Raw nest. */
  RAW_NEST,

  /** Cleaned nest. */
  CLEANED_NEST;

  /**
   * Finds the product for a code in a path. An unknown text is not a product.
   *
   * @param text the code text, for example RAW_NEST
   * @return the product code
   * @throws BusinessException PRD-001 when the text is not a product code
   */
  public static ProductCode parse(String text) {
    try {
      return ProductCode.valueOf(text);
    } catch (IllegalArgumentException ex) {
      throw new BusinessException(ErrorCode.PRODUCT_NOT_FOUND);
    }
  }
}
