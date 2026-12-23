package com.birdnest.market.listing.dto;

import com.birdnest.market.location.dto.PlaceResponse;

/** The seller block of a post: the shop name, and the province and commune. No phone or address. */
public class SellerResponse {

  private final long id;
  private final String name;
  private final PlaceResponse province;
  private final PlaceResponse commune;

  /**
   * Creates the seller block.
   *
   * @param id the seller ID
   * @param name the shop name
   * @param province the province, or null when the seller has no location
   * @param commune the commune, or null when the seller has no location
   */
  public SellerResponse(long id, String name, PlaceResponse province, PlaceResponse commune) {
    this.id = id;
    this.name = name;
    this.province = province;
    this.commune = commune;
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
}
