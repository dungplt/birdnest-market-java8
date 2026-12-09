package com.birdnest.market.common;

/** A business rule failure. The handler turns it into the error code it carries. */
public class BusinessException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final ErrorCode errorCode;

  /**
   * Creates the exception.
   *
   * @param errorCode the error code to return
   */
  public BusinessException(ErrorCode errorCode) {
    super(errorCode.getMessage());
    this.errorCode = errorCode;
  }

  /**
   * Returns the error code.
   *
   * @return the error code
   */
  public ErrorCode getErrorCode() {
    return errorCode;
  }
}
