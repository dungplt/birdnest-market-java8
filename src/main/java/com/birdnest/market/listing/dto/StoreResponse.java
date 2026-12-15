package com.birdnest.market.listing.dto;

import com.birdnest.market.common.PageResponse;

/** A seller's store: the seller block and one page of the public posts. */
public class StoreResponse {

  private final StoreSellerResponse seller;
  private final PageResponse<SummaryResponse> listings;

  /**
   * Creates the store.
   *
   * @param seller the seller block
   * @param listings one page of the public posts
   */
  public StoreResponse(StoreSellerResponse seller, PageResponse<SummaryResponse> listings) {
    this.seller = seller;
    this.listings = listings;
  }

  public StoreSellerResponse getSeller() {
    return seller;
  }

  public PageResponse<SummaryResponse> getListings() {
    return listings;
  }
}
