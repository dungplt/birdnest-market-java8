package com.birdnest.market.common;

import org.springframework.http.HttpStatus;

/**
 * Every error code of the API. The code, status, and message are part of the API contract.
 */
public enum ErrorCode {

  /** Request data is not valid. */
  VALIDATION_FAILED("COM-001", HttpStatus.BAD_REQUEST, "Request data is not valid."),

  /** Request body or parameter cannot be read. */
  MALFORMED_REQUEST("COM-002", HttpStatus.BAD_REQUEST,
      "Request body or parameter cannot be read."),

  /** Unexpected server error. */
  INTERNAL_ERROR("COM-003", HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error."),

  /** Login is required or the token is not valid. */
  UNAUTHENTICATED("AUTH-001", HttpStatus.UNAUTHORIZED,
      "Login is required or the token is not valid."),

  /** The role of this user cannot do this action. */
  FORBIDDEN("AUTH-002", HttpStatus.FORBIDDEN, "The role of this user cannot do this action."),

  /** Phone or password is wrong. */
  INVALID_CREDENTIALS("AUTH-003", HttpStatus.UNAUTHORIZED, "Phone or password is wrong."),

  /** This account is locked. */
  ACCOUNT_LOCKED("AUTH-004", HttpStatus.FORBIDDEN, "This account is locked."),

  /** Refresh token is not valid, expired, or revoked. */
  INVALID_REFRESH_TOKEN("AUTH-005", HttpStatus.UNAUTHORIZED,
      "Refresh token is not valid, expired, or revoked."),

  /** Reset code is wrong, expired, or used. */
  INVALID_RESET_CODE("AUTH-006", HttpStatus.BAD_REQUEST,
      "Reset code is wrong, expired, or used."),

  /** This phone is already registered. */
  PHONE_TAKEN("ACC-001", HttpStatus.CONFLICT, "This phone is already registered."),

  /** Old password is wrong. */
  OLD_PASSWORD_WRONG("ACC-002", HttpStatus.BAD_REQUEST, "Old password is wrong."),

  /** User not found. */
  USER_NOT_FOUND("ACC-003", HttpStatus.NOT_FOUND, "User not found."),

  /** An admin cannot lock or change the role of the own account. */
  SELF_CHANGE_NOT_ALLOWED("ACC-004", HttpStatus.CONFLICT,
      "An admin cannot lock or change the role of the own account."),

  /** A seller request is already pending. */
  SELLER_REQUEST_PENDING("SEL-001", HttpStatus.CONFLICT, "A seller request is already pending."),

  /** This user is already a seller. */
  ALREADY_SELLER("SEL-002", HttpStatus.CONFLICT, "This user is already a seller."),

  /** Seller request not found. */
  SELLER_REQUEST_NOT_FOUND("SEL-003", HttpStatus.NOT_FOUND, "Seller request not found."),

  /** This seller request is already reviewed. */
  SELLER_REQUEST_NOT_PENDING("SEL-004", HttpStatus.CONFLICT,
      "This seller request is already reviewed."),

  /** This user is not a seller. */
  NOT_A_SELLER("SEL-005", HttpStatus.CONFLICT, "This user is not a seller."),

  /** Product not found. */
  PRODUCT_NOT_FOUND("PRD-001", HttpStatus.NOT_FOUND, "Product not found."),

  /** Price is below the minimum price of the product. */
  PRICE_BELOW_MINIMUM("PRD-002", HttpStatus.BAD_REQUEST,
      "Price is below the minimum price of the product."),

  /** Quantity is not valid. */
  QUANTITY_INVALID("PRD-003", HttpStatus.BAD_REQUEST, "Quantity is not valid."),

  /** Setting not found. */
  SETTING_NOT_FOUND("SET-001", HttpStatus.NOT_FOUND, "Setting not found."),

  /** Setting value is not valid. */
  SETTING_VALUE_INVALID("SET-002", HttpStatus.BAD_REQUEST, "Setting value is not valid."),

  /** Deposit percents must add up to 100. */
  DEPOSIT_SUM_INVALID("SET-003", HttpStatus.BAD_REQUEST,
      "Deposit percents must add up to 100."),

  /** Post not found. */
  LISTING_NOT_FOUND("LST-001", HttpStatus.NOT_FOUND, "Post not found."),

  /** Not enough free stock for the post. */
  FREE_STOCK_NOT_ENOUGH("LST-002", HttpStatus.CONFLICT, "Not enough free stock."),

  /** Stock is below the quantity on switched-on posts. */
  STOCK_BELOW_LISTINGS("LST-003", HttpStatus.CONFLICT,
      "Stock is below the quantity on switched-on posts."),

  /** The seller must set the province and commune first. */
  LOCATION_NOT_SET("LST-004", HttpStatus.CONFLICT, "Set the province and commune first."),

  /** Store not found. */
  STORE_NOT_FOUND("LST-005", HttpStatus.NOT_FOUND, "Store not found."),

  /** Photo link is not valid. */
  PHOTO_LINK_INVALID("LST-006", HttpStatus.BAD_REQUEST, "Photo link is not valid."),

  /** Photo upload is not available. */
  PHOTO_UPLOAD_NOT_AVAILABLE("LST-007", HttpStatus.SERVICE_UNAVAILABLE,
      "Photo upload is not available."),

  /** Only an admin can set the promotion of a post. */
  PROMOTION_ADMIN_ONLY("LST-008", HttpStatus.FORBIDDEN,
      "Only an admin can set the promotion of a post."),

  /** Tag not found. */
  TAG_NOT_FOUND("TAG-001", HttpStatus.NOT_FOUND, "Tag not found."),

  /** Only an admin can set this tag. */
  TAG_ADMIN_ONLY("TAG-002", HttpStatus.FORBIDDEN, "Only an admin can set this tag."),

  /** This tag already exists. */
  TAG_EXISTS("TAG-003", HttpStatus.CONFLICT, "This tag already exists."),

  /** This tag is not a special tag. */
  TAG_NOT_SPECIAL("TAG-004", HttpStatus.BAD_REQUEST, "This tag is not a special tag."),

  /** Province or commune is not valid. */
  LOCATION_INVALID("LOC-001", HttpStatus.BAD_REQUEST, "Province or commune is not valid."),

  /** Order not found. */
  ORDER_NOT_FOUND("ORD-001", HttpStatus.NOT_FOUND, "Order not found."),

  /** The order cannot change to that status. */
  ORDER_STATUS_INVALID("ORD-002", HttpStatus.CONFLICT,
      "This order cannot change to that status."),

  /** Not enough quantity on the post for the ordered grams. */
  LINE_QUANTITY_NOT_ENOUGH("ORD-003", HttpStatus.CONFLICT, "Not enough quantity on the post."),

  /** The buyer cannot order from own post. */
  OWN_LISTING("ORD-004", HttpStatus.CONFLICT, "You cannot order from your own post."),

  /** Online payment is not available yet. */
  ONLINE_NOT_AVAILABLE("ORD-005", HttpStatus.BAD_REQUEST,
      "Online payment is not available yet."),

  /** The cart is empty. */
  CART_EMPTY("ORD-006", HttpStatus.CONFLICT, "The cart is empty."),

  /** The cart changed during checkout. The buyer tries again. */
  CART_CHANGED("ORD-007", HttpStatus.CONFLICT,
      "The cart changed during checkout. Try again.");

  private final String code;
  private final HttpStatus status;
  private final String message;

  ErrorCode(String code, HttpStatus status, String message) {
    this.code = code;
    this.status = status;
    this.message = message;
  }

  /**
   * Returns the code text, for example COM-001.
   *
   * @return the code text
   */
  public String getCode() {
    return code;
  }

  /**
   * Returns the HTTP status of this error.
   *
   * @return the HTTP status
   */
  public HttpStatus getStatus() {
    return status;
  }

  /**
   * Returns the fixed English message.
   *
   * @return the message
   */
  public String getMessage() {
    return message;
  }
}
