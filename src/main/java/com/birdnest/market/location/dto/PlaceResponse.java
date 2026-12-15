package com.birdnest.market.location.dto;

/** A province or a commune in the API format: its code and its name. */
public class PlaceResponse {

  private final String code;
  private final String name;

  /**
   * Creates the response.
   *
   * @param code the code
   * @param name the full name
   */
  public PlaceResponse(String code, String name) {
    this.code = code;
    this.name = name;
  }

  public String getCode() {
    return code;
  }

  public String getName() {
    return name;
  }
}
