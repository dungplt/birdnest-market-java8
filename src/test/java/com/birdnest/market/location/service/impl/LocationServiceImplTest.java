package com.birdnest.market.location.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.location.dto.LocationRequest;
import com.birdnest.market.location.dto.LocationResponse;
import com.birdnest.market.location.dto.PlaceResponse;
import com.birdnest.market.location.service.LocationService;
import com.birdnest.market.product.ProductTestSupport;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Service tests of {@link LocationServiceImpl}. */
class LocationServiceImplTest extends PostgresTestBase {

  private static final String HANOI = "01";
  private static final String HANOI_NAME = "Thành phố Hà Nội";
  private static final String BA_DINH = "00004";
  private static final String BA_DINH_NAME = "Phường Ba Đình";
  private static final String HO_TRAM = "26620";
  private static final String HO_CHI_MINH = "79";
  private static final String UNKNOWN_PROVINCE = "99";
  private static final String UNKNOWN_COMMUNE = "99999";

  private final LocationService locations;
  private final ProductTestSupport products;

  @Autowired
  LocationServiceImplTest(LocationService locations, ProductTestSupport products) {
    this.locations = locations;
    this.products = products;
  }

  @Test
  void setStoresCommuneAndReturnsNames() {
    long sellerId = products.saveUser(true);

    LocationResponse response = locations.setOwnLocation(sellerId, request(HANOI, BA_DINH));

    assertEquals(HANOI_NAME, response.getProvince().getName());
    assertEquals(BA_DINH_NAME, response.getCommune().getName());
    assertEquals(BA_DINH, response.getCommune().getCode());
    assertEquals(BA_DINH, locations.ownLocation(sellerId).getCommune().getCode());
  }

  @Test
  void setRejectsUserWithoutSellerFlag() {
    long userId = products.saveUser(false);

    BusinessException ex = assertThrows(BusinessException.class,
        () -> locations.setOwnLocation(userId, request(HANOI, BA_DINH)));

    assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
  }

  @Test
  void setRejectsCommuneOfOtherProvince() {
    long sellerId = products.saveUser(true);

    BusinessException ex = assertThrows(BusinessException.class,
        () -> locations.setOwnLocation(sellerId, request(HANOI, HO_TRAM)));

    assertEquals(ErrorCode.LOCATION_INVALID, ex.getErrorCode());
  }

  @Test
  void setRejectsUnknownProvince() {
    long sellerId = products.saveUser(true);

    BusinessException ex = assertThrows(BusinessException.class,
        () -> locations.setOwnLocation(sellerId, request(UNKNOWN_PROVINCE, BA_DINH)));

    assertEquals(ErrorCode.LOCATION_INVALID, ex.getErrorCode());
  }

  @Test
  void ownLocationOfNewUserIsUnset() {
    long userId = products.saveUser(false);

    LocationResponse response = locations.ownLocation(userId);

    assertNull(response.getProvince());
    assertNull(response.getCommune());
  }

  @Test
  void communesOfUnknownProvinceAreRejected() {
    BusinessException ex = assertThrows(BusinessException.class,
        () -> locations.listCommunes(UNKNOWN_PROVINCE));

    assertEquals(ErrorCode.LOCATION_INVALID, ex.getErrorCode());
  }

  @Test
  void communesOfProvinceAreSortedByCode() {
    List<PlaceResponse> communes = locations.listCommunes(HANOI);

    assertEquals(BA_DINH, communes.get(0).getCode());
  }

  @Test
  void findLocationReturnsNamesOfCommuneCode() {
    Optional<LocationResponse> found = locations.findLocation(HO_TRAM);

    assertEquals(HO_CHI_MINH, found.get().getProvince().getCode());
    assertEquals(HO_TRAM, found.get().getCommune().getCode());
  }

  @Test
  void findLocationOfUnknownOrMissingCodeIsEmpty() {
    assertFalse(locations.findLocation(UNKNOWN_COMMUNE).isPresent());
    assertFalse(locations.findLocation(null).isPresent());
  }

  private static LocationRequest request(String provinceCode, String communeCode) {
    LocationRequest request = new LocationRequest();
    request.setProvinceCode(provinceCode);
    request.setCommuneCode(communeCode);
    return request;
  }
}
