package com.birdnest.market.listing.dto;

import java.util.List;

/** The search, filters, and sort of the public post list, as the request sends them. */
public class PostFilter {

  private final String query;
  private final String productCode;
  private final List<String> provinceCodes;
  private final PostSort sort;

  /**
   * Creates the filter. Each value can be null, which means no condition.
   *
   * @param query the search text
   * @param productCode the product type to keep
   * @param provinceCodes the seller provinces to keep
   * @param sort the order, null for newest first
   */
  public PostFilter(String query, String productCode, List<String> provinceCodes,
      PostSort sort) {
    this.query = query;
    this.productCode = productCode;
    this.provinceCodes = provinceCodes;
    this.sort = sort;
  }

  public String getQuery() {
    return query;
  }

  public String getProductCode() {
    return productCode;
  }

  public List<String> getProvinceCodes() {
    return provinceCodes;
  }

  public PostSort getSort() {
    return sort;
  }
}
