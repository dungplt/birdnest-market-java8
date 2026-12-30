package com.birdnest.market.listing.dto;

import java.util.List;

/** A post in a list, with its lowest and highest price, its stock state, and its seller. */
public class SummaryResponse {

  private final long id;
  private final String title;
  private final long priceFrom;
  private final long priceTo;
  private final boolean outOfStock;
  private final List<String> images;
  private final SellerResponse seller;
  private final List<TagResponse> tags;

  /**
   * Creates the summary.
   *
   * @param id the post ID
   * @param title the title
   * @param priceFrom the lowest price per 100 g of the lines, in whole VND
   * @param priceTo the highest price per 100 g of the lines, in whole VND
   * @param outOfStock true when all lines have 0 g
   * @param images the photo links in order
   * @param seller the seller block
   * @param tags the tags that count now
   */
  public SummaryResponse(long id, String title, long priceFrom, long priceTo, boolean outOfStock,
      List<String> images, SellerResponse seller, List<TagResponse> tags) {
    this.id = id;
    this.title = title;
    this.priceFrom = priceFrom;
    this.priceTo = priceTo;
    this.outOfStock = outOfStock;
    this.images = images;
    this.seller = seller;
    this.tags = tags;
  }

  public long getId() {
    return id;
  }

  public String getTitle() {
    return title;
  }

  public long getPriceFrom() {
    return priceFrom;
  }

  public long getPriceTo() {
    return priceTo;
  }

  public boolean isOutOfStock() {
    return outOfStock;
  }

  public List<String> getImages() {
    return images;
  }

  public SellerResponse getSeller() {
    return seller;
  }

  public List<TagResponse> getTags() {
    return tags;
  }
}
