package com.birdnest.market.listing.dto;

/** The order of a public list of posts. */
public enum PostSort {

  /** Newest post first. */
  NEWEST,

  /** Lowest price per 100 g first. Out-of-stock posts come last. */
  PRICE_ASC,

  /** Highest price per 100 g first. Out-of-stock posts come last. */
  PRICE_DESC,

  /** Highest priority first, then newest. Out-of-stock posts come last. */
  PRIORITY
}
