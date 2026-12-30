package com.birdnest.market.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** Unit tests of the error code list. */
class ErrorCodeTest {

  private static final Pattern CODE_FORMAT = Pattern.compile("^[A-Z]{3,4}-[0-9]{3}$");

  @Test
  void codesAreUnique() {
    Set<String> codes = new HashSet<>();
    for (ErrorCode error : ErrorCode.values()) {
      codes.add(error.getCode());
    }

    assertEquals(ErrorCode.values().length, codes.size());
  }

  @Test
  void codesMatchFormat() {
    for (ErrorCode error : ErrorCode.values()) {
      assertTrue(CODE_FORMAT.matcher(error.getCode()).matches(), error.getCode());
    }
  }

  @Test
  void orderCodesHaveTheCodeAndStatusOfTheApi() {
    assertEquals("ORD-001", ErrorCode.ORDER_NOT_FOUND.getCode());
    assertEquals(HttpStatus.NOT_FOUND, ErrorCode.ORDER_NOT_FOUND.getStatus());
    assertEquals("ORD-002", ErrorCode.ORDER_STATUS_INVALID.getCode());
    assertEquals(HttpStatus.CONFLICT, ErrorCode.ORDER_STATUS_INVALID.getStatus());
    assertEquals("ORD-003", ErrorCode.LINE_QUANTITY_NOT_ENOUGH.getCode());
    assertEquals(HttpStatus.CONFLICT, ErrorCode.LINE_QUANTITY_NOT_ENOUGH.getStatus());
    assertEquals("ORD-004", ErrorCode.OWN_LISTING.getCode());
    assertEquals(HttpStatus.CONFLICT, ErrorCode.OWN_LISTING.getStatus());
    assertEquals("ORD-005", ErrorCode.ONLINE_NOT_AVAILABLE.getCode());
    assertEquals(HttpStatus.BAD_REQUEST, ErrorCode.ONLINE_NOT_AVAILABLE.getStatus());
    assertEquals("ORD-006", ErrorCode.CART_EMPTY.getCode());
    assertEquals(HttpStatus.CONFLICT, ErrorCode.CART_EMPTY.getStatus());
    assertEquals("ORD-007", ErrorCode.CART_CHANGED.getCode());
    assertEquals(HttpStatus.CONFLICT, ErrorCode.CART_CHANGED.getStatus());
  }

  @Test
  void photoCodesHaveTheCodeAndStatusOfTheApi() {
    assertEquals("LST-006", ErrorCode.PHOTO_LINK_INVALID.getCode());
    assertEquals(HttpStatus.BAD_REQUEST, ErrorCode.PHOTO_LINK_INVALID.getStatus());
    assertEquals("LST-007", ErrorCode.PHOTO_UPLOAD_NOT_AVAILABLE.getCode());
    assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
        ErrorCode.PHOTO_UPLOAD_NOT_AVAILABLE.getStatus());
  }

  @Test
  void tagCodesHaveTheCodeAndStatusOfTheApi() {
    assertEquals("TAG-001", ErrorCode.TAG_NOT_FOUND.getCode());
    assertEquals(HttpStatus.NOT_FOUND, ErrorCode.TAG_NOT_FOUND.getStatus());
    assertEquals("TAG-002", ErrorCode.TAG_ADMIN_ONLY.getCode());
    assertEquals(HttpStatus.FORBIDDEN, ErrorCode.TAG_ADMIN_ONLY.getStatus());
    assertEquals("TAG-003", ErrorCode.TAG_EXISTS.getCode());
    assertEquals(HttpStatus.CONFLICT, ErrorCode.TAG_EXISTS.getStatus());
    assertEquals("TAG-004", ErrorCode.TAG_NOT_SPECIAL.getCode());
    assertEquals(HttpStatus.BAD_REQUEST, ErrorCode.TAG_NOT_SPECIAL.getStatus());
  }

  @Test
  void sellerPromotionIsForbidden() {
    assertEquals("LST-008", ErrorCode.PROMOTION_ADMIN_ONLY.getCode());
    assertEquals(HttpStatus.FORBIDDEN, ErrorCode.PROMOTION_ADMIN_ONLY.getStatus());
  }

  @Test
  void messagesAreNotBlank() {
    for (ErrorCode error : ErrorCode.values()) {
      assertTrue(error.getMessage() != null && !error.getMessage().trim().isEmpty(),
          error.name());
    }
  }
}
