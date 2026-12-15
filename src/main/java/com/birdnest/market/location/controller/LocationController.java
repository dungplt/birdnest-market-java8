package com.birdnest.market.location.controller;

import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.location.dto.PlaceResponse;
import com.birdnest.market.location.service.LocationService;
import java.util.List;
import javax.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public endpoints that list the provinces and the communes. */
@RestController
@RequestMapping("/api/locations")
@Validated
public class LocationController {

  private final LocationService locationService;

  /**
   * Creates the controller.
   *
   * @param locationService the location logic
   */
  public LocationController(LocationService locationService) {
    this.locationService = locationService;
  }

  /**
   * Lists the provinces, sorted by code.
   *
   * @return the provinces
   */
  @GetMapping("/provinces")
  public List<PlaceResponse> provinces() {
    return locationService.listProvinces();
  }

  /**
   * Lists the communes of a province, sorted by code.
   *
   * @param code the province code in the path
   * @return the communes
   */
  @GetMapping("/provinces/{code}/communes")
  public List<PlaceResponse> communes(
      @PathVariable("code") @Size(max = ValidationLimits.KEY_MAX) String code) {
    return locationService.listCommunes(code);
  }
}
