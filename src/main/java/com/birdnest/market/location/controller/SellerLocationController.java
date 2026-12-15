package com.birdnest.market.location.controller;

import com.birdnest.market.location.dto.LocationRequest;
import com.birdnest.market.location.dto.LocationResponse;
import com.birdnest.market.location.service.LocationService;
import javax.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints for a user to read the own location, and for a seller to set it. */
@RestController
@RequestMapping("/api/seller/location")
public class SellerLocationController {

  private final LocationService locationService;

  /**
   * Creates the controller.
   *
   * @param locationService the location logic
   */
  public SellerLocationController(LocationService locationService) {
    this.locationService = locationService;
  }

  /**
   * Returns the location of the caller.
   *
   * @param jwt the access token of the caller
   * @return the location, with null parts when not set
   */
  @GetMapping
  public LocationResponse getOwn(@AuthenticationPrincipal Jwt jwt) {
    return locationService.ownLocation(Long.valueOf(jwt.getSubject()));
  }

  /**
   * Sets the location of the caller.
   *
   * @param jwt the access token of the caller
   * @param request the province code and the commune code
   * @return the location after the change
   */
  @PutMapping
  public LocationResponse setOwn(@AuthenticationPrincipal Jwt jwt,
      @Valid @RequestBody LocationRequest request) {
    return locationService.setOwnLocation(Long.valueOf(jwt.getSubject()), request);
  }
}
