package com.birdnest.market.listing.dto;

import com.birdnest.market.location.dto.PlaceResponse;
import java.time.Instant;

/** The seller block of a store: the seller block of a post, the join date, and the post count. */
public class StoreSellerResponse {

  private final long id;
  private final String name;
  private final PlaceResponse province;
  private final PlaceResponse commune;
  private final Instant joinedAt;
  private final long listingCount;

  /**
   * Creates the store seller block.
   *
   * @param seller the seller block of the posts
   * @param joinedAt the account creation time
   * @param listingCount the number of public posts, not filtered
   */
  public StoreSellerResponse(SellerResponse seller, Instant joinedAt, long listingCount) {
    this.id = seller.getId();
    this.name = seller.getName();
    this.province = seller.getProvince();
    this.commune = seller.getCommune();
    this.joinedAt = joinedAt;
    this.listingCount = listingCount;
  }

  public long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public PlaceResponse getProvince() {
    return province;
  }

  public PlaceResponse getCommune() {
    return commune;
  }

  public Instant getJoinedAt() {
    return joinedAt;
  }

  public long getListingCount() {
    return listingCount;
  }
}
