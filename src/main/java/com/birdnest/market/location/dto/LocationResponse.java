package com.birdnest.market.location.dto;

/** A location in the API format. Both parts are null when the location is not set. */
public class LocationResponse {

  private final PlaceResponse province;
  private final PlaceResponse commune;

  /**
   * Creates the response.
   *
   * @param province the province, or null when not set
   * @param commune the commune, or null when not set
   */
  public LocationResponse(PlaceResponse province, PlaceResponse commune) {
    this.province = province;
    this.commune = commune;
  }

  public PlaceResponse getProvince() {
    return province;
  }

  public PlaceResponse getCommune() {
    return commune;
  }
}
