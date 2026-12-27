package com.birdnest.market.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;

/** Unit tests of the page limits. */
class PagingTest {

  private static final int LAST_PAGE_OF_MAX_SIZE =
      Integer.MAX_VALUE / ValidationLimits.PAGE_SIZE_MAX;

  @Test
  void nullValuesTakeTheDefaults() {
    assertEquals(PageRequest.of(ValidationLimits.PAGE_DEFAULT, ValidationLimits.PAGE_SIZE_DEFAULT),
        Paging.of(null, null));
  }

  @Test
  void lastPageWithinTheIntegerLimitIsAccepted() {
    assertEquals(LAST_PAGE_OF_MAX_SIZE,
        Paging.of(LAST_PAGE_OF_MAX_SIZE, ValidationLimits.PAGE_SIZE_MAX).getPageNumber());
  }

  @Test
  void valuesOutsideTheLimitsAreRejected() {
    assertRejected(-1, 1);
    assertRejected(0, 0);
    assertRejected(0, ValidationLimits.PAGE_SIZE_MAX + 1);
    assertRejected(LAST_PAGE_OF_MAX_SIZE + 1, ValidationLimits.PAGE_SIZE_MAX);
    assertRejected(Integer.MAX_VALUE, ValidationLimits.PAGE_SIZE_MAX);
  }

  private static void assertRejected(int page, int size) {
    BusinessException ex = assertThrows(BusinessException.class, () -> Paging.of(page, size));
    assertEquals(ErrorCode.VALIDATION_FAILED, ex.getErrorCode());
  }
}
