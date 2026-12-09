package com.birdnest.market.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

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
  void messagesAreNotBlank() {
    for (ErrorCode error : ErrorCode.values()) {
      assertTrue(error.getMessage() != null && !error.getMessage().trim().isEmpty(),
          error.name());
    }
  }
}
