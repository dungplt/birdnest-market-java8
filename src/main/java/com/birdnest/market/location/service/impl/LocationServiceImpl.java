package com.birdnest.market.location.service.impl;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.location.dto.LocationRequest;
import com.birdnest.market.location.dto.LocationResponse;
import com.birdnest.market.location.dto.PlaceResponse;
import com.birdnest.market.location.entity.Commune;
import com.birdnest.market.location.entity.Province;
import com.birdnest.market.location.repository.CommuneRepository;
import com.birdnest.market.location.repository.ProvinceRepository;
import com.birdnest.market.location.service.LocationService;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Provinces, communes, and the location of a seller. */
@Service
public class LocationServiceImpl implements LocationService {

  private final ProvinceRepository provinces;
  private final CommuneRepository communes;
  private final AppUserRepository users;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param provinces data access for provinces
   * @param communes data access for communes
   * @param users data access for users
   * @param clock the clock for all times
   */
  public LocationServiceImpl(ProvinceRepository provinces, CommuneRepository communes,
      AppUserRepository users, Clock clock) {
    this.provinces = provinces;
    this.communes = communes;
    this.users = users;
    this.clock = clock;
  }

  @Override
  public List<PlaceResponse> listProvinces() {
    return provinces.findAllByOrderByCodeAsc().stream()
        .map(p -> new PlaceResponse(p.getCode(), p.getName()))
        .collect(Collectors.toList());
  }

  @Override
  public List<PlaceResponse> listCommunes(String provinceCode) {
    if (!provinces.existsById(provinceCode)) {
      throw new BusinessException(ErrorCode.LOCATION_INVALID);
    }
    return communes.findByProvinceCodeOrderByCodeAsc(provinceCode).stream()
        .map(c -> new PlaceResponse(c.getCode(), c.getName()))
        .collect(Collectors.toList());
  }

  @Override
  public LocationResponse ownLocation(Long userId) {
    return users.findById(userId).map(AppUser::getCommuneCode)
        .flatMap(this::findLocation)
        .orElseGet(() -> new LocationResponse(null, null));
  }

  /**
   * Sets the commune of a seller. The seller flag is read from the database, and the commune must
   * belong to the given province.
   *
   * @param sellerId the seller ID
   * @param request the province code and the commune code
   * @return the location after the change
   */
  @Transactional
  @Override
  public LocationResponse setOwnLocation(Long sellerId, LocationRequest request) {
    AppUser user = users.findById(sellerId).filter(AppUser::isSeller)
        .orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN));
    Commune commune = communes.findById(request.getCommuneCode())
        .filter(c -> c.getProvinceCode().equals(request.getProvinceCode()))
        .orElseThrow(() -> new BusinessException(ErrorCode.LOCATION_INVALID));
    user.setCommuneCode(commune.getCode());
    user.setUpdatedAt(Instant.now(clock));
    return toResponse(commune);
  }

  @Override
  public Optional<LocationResponse> findLocation(String communeCode) {
    return Optional.ofNullable(communeCode).flatMap(communes::findById).map(this::toResponse);
  }

  private LocationResponse toResponse(Commune commune) {
    Province province = provinces.findById(commune.getProvinceCode())
        .orElseThrow(IllegalStateException::new);
    return new LocationResponse(new PlaceResponse(province.getCode(), province.getName()),
        new PlaceResponse(commune.getCode(), commune.getName()));
  }
}
