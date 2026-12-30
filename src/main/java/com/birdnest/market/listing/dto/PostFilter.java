package com.birdnest.market.listing.dto;

import java.util.List;

/** The search, filters, and sort of the public post list, as the request sends them. */
public class PostFilter {

  private final String query;
  private final String productCode;
  private final List<String> provinceCodes;
  private final PostSort sort;
  private final List<String> tagCodes;

  /**
   * Creates the filter. Each value can be null, which means no condition.
   *
   * @param query the search text
   * @param productCode the product type to keep
   * @param provinceCodes the seller provinces to keep
   * @param sort the order, null for the default order
   * @param tagCodes the tags to keep
   */
  public PostFilter(String query, String productCode, List<String> provinceCodes,
      PostSort sort, List<String> tagCodes) {
    this.tagCodes = tagCodes;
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

  public List<String> getTagCodes() {
    return tagCodes;
  }

  public PostSort getSort() {
    return sort;
  }
}
