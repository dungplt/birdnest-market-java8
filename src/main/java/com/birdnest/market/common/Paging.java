package com.birdnest.market.common;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/** Builds the page request of every list, with one set of limits. */
public final class Paging {

  private Paging() {}

  /**
   * Builds a page request with no sort. The query sets the order.
   *
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page request
   * @throws BusinessException COM-001 when a value is outside the limits
   */
  public static PageRequest of(Integer page, Integer size) {
    return of(page, size, Sort.unsorted());
  }

  /**
   * Builds a page request. Hibernate counts the rows before the page in an {@code int}, so a
   * page that starts after the largest {@code int} is an error too.
   *
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @param sort the sort order
   * @return the page request
   * @throws BusinessException COM-001 when a value is outside the limits
   */
  public static PageRequest of(Integer page, Integer size, Sort sort) {
    int pageIndex = page == null ? ValidationLimits.PAGE_DEFAULT : page;
    int pageSize = size == null ? ValidationLimits.PAGE_SIZE_DEFAULT : size;
    if (pageIndex < ValidationLimits.PAGE_DEFAULT || pageSize < 1
        || pageSize > ValidationLimits.PAGE_SIZE_MAX
        || (long) pageIndex * pageSize > Integer.MAX_VALUE) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }
    return PageRequest.of(pageIndex, pageSize, sort);
  }
}
