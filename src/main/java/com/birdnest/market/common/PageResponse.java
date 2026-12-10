package com.birdnest.market.common;

import java.util.List;
import org.springframework.data.domain.Page;

/** A page of items in the API paging format. */
public class PageResponse<T> {

  private final List<T> items;
  private final int page;
  private final int size;
  private final long totalElements;
  private final int totalPages;

  /**
   * Creates the page.
   *
   * @param items the items of this page
   * @param page the page index, from 0
   * @param size the page size
   * @param totalElements the number of items in all pages
   * @param totalPages the number of pages
   */
  public PageResponse(List<T> items, int page, int size, long totalElements, int totalPages) {
    this.items = items;
    this.page = page;
    this.size = size;
    this.totalElements = totalElements;
    this.totalPages = totalPages;
  }

  /**
   * Converts a Spring page.
   *
   * @param source the Spring page
   * @param <T> the item type
   * @return the page in the API format
   */
  public static <T> PageResponse<T> from(Page<T> source) {
    return new PageResponse<>(source.getContent(), source.getNumber(), source.getSize(),
        source.getTotalElements(), source.getTotalPages());
  }

  /**
   * Returns the items of this page.
   *
   * @return the items
   */
  public List<T> getItems() {
    return items;
  }

  /**
   * Returns the page index.
   *
   * @return the page index, from 0
   */
  public int getPage() {
    return page;
  }

  /**
   * Returns the page size.
   *
   * @return the page size
   */
  public int getSize() {
    return size;
  }

  /**
   * Returns the number of items in all pages.
   *
   * @return the total number of items
   */
  public long getTotalElements() {
    return totalElements;
  }

  /**
   * Returns the number of pages.
   *
   * @return the total number of pages
   */
  public int getTotalPages() {
    return totalPages;
  }
}
