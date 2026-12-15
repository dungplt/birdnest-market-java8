package com.birdnest.market.location.service;

import com.birdnest.market.location.dto.LocationRequest;
import com.birdnest.market.location.dto.LocationResponse;
import com.birdnest.market.location.dto.PlaceResponse;
import java.util.List;
import java.util.Optional;

/** Provinces, communes, and the location of a seller. */
public interface LocationService {

  /**
   * Returns the provinces, sorted by code.
   *
   * @return the provinces
   */
  List<PlaceResponse> listProvinces();

  /**
   * Returns the communes of a province, sorted by code.
   *
   * @param provinceCode the province code
   * @return the communes
   * @throws com.birdnest.market.common.BusinessException LOC-001 when the province is unknown
   */
  List<PlaceResponse> listCommunes(String provinceCode);

  /**
   * Returns the location of a user. A user without a location gets null parts.
   *
   * @param userId the user ID
   * @return the location
   */
  LocationResponse ownLocation(Long userId);

  /**
   * Sets the location of a seller. The commune must be in the province.
   *
   * @param sellerId the seller ID
   * @param request the province code and the commune code
   * @return the location after the change
   * @throws com.birdnest.market.common.BusinessException AUTH-002 when the user is not a seller,
   *     or LOC-001 when the commune is not in the province
   */
  LocationResponse setOwnLocation(Long sellerId, LocationRequest request);

  /**
   * Finds the province and commune of a commune code. Later features use it to show a location.
   *
   * @param communeCode the commune code, may be null
   * @return the location, or empty when the commune is unknown
   */
  Optional<LocationResponse> findLocation(String communeCode);
}
