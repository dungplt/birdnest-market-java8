package com.birdnest.market.location.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.product.ProductTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** API tests of the location endpoints: public province and commune lists, and seller location. */
class LocationApiTest extends PostgresTestBase {

  private static final String PROVINCES_PATH = "/api/locations/provinces";
  private static final String COMMUNES_PATH = "/api/locations/provinces/{code}/communes";
  private static final String SELLER_LOCATION_PATH = "/api/seller/location";
  private static final String HANOI = "01";
  private static final String HANOI_NAME = "Thành phố Hà Nội";
  private static final String BA_DINH = "00004";
  private static final String BA_DINH_NAME = "Phường Ba Đình";
  private static final String HO_TRAM = "26620";
  private static final String HO_TRAM_NAME = "Xã Hồ Tràm";
  private static final String HO_CHI_MINH = "79";
  private static final String CA_MAU = "96";
  private static final String UNKNOWN_PROVINCE = "99";
  private static final int PROVINCE_COUNT = 34;
  private static final int LAST_PROVINCE_INDEX = 33;

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ProductTestSupport products;

  @Autowired
  LocationApiTest(MockMvc mockMvc, ApiTestSupport support, ProductTestSupport products) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.products = products;
  }

  @Test
  void listsProvincesAndCommunesWithoutToken() throws Exception {
    mockMvc.perform(get(PROVINCES_PATH))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(PROVINCE_COUNT)))
        .andExpect(jsonPath("$[0].code").value(HANOI))
        .andExpect(jsonPath("$[0].name").value(HANOI_NAME))
        .andExpect(jsonPath("$[" + LAST_PROVINCE_INDEX + "].code").value(CA_MAU));

    mockMvc.perform(get(COMMUNES_PATH, HANOI))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].code").value(BA_DINH))
        .andExpect(jsonPath("$[0].name").value(BA_DINH_NAME));
  }

  @Test
  void unknownProvinceIsRejected() throws Exception {
    mockMvc.perform(get(COMMUNES_PATH, UNKNOWN_PROVINCE))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("LOC-001"));
  }

  @Test
  void longProvinceCodeInPathIsRejected() throws Exception {
    mockMvc.perform(get(COMMUNES_PATH, longText()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void sellerSetsAndReadsLocation() throws Exception {
    String token = products.newSellerToken();

    putLocation(token, locationBody(HANOI, BA_DINH))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.province.code").value(HANOI))
        .andExpect(jsonPath("$.province.name").value(HANOI_NAME))
        .andExpect(jsonPath("$.commune.code").value(BA_DINH))
        .andExpect(jsonPath("$.commune.name").value(BA_DINH_NAME));

    getLocation(token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.province.code").value(HANOI))
        .andExpect(jsonPath("$.commune.code").value(BA_DINH));
  }

  @Test
  void unsetLocationShowsNulls() throws Exception {
    String token = products.newUserToken();

    getLocation(token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.province").value(nullValue()))
        .andExpect(jsonPath("$.commune").value(nullValue()));
  }

  @Test
  void communeOfOtherProvinceIsRejected() throws Exception {
    String token = products.newSellerToken();

    putLocation(token, locationBody(HANOI, HO_TRAM))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("LOC-001"));
    putLocation(token, locationBody(HO_CHI_MINH, HO_TRAM))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.commune.name").value(HO_TRAM_NAME));
  }

  @Test
  void unknownProvinceInLocationIsRejected() throws Exception {
    String token = products.newSellerToken();

    putLocation(token, locationBody(UNKNOWN_PROVINCE, BA_DINH))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("LOC-001"));
  }

  @Test
  void missingCommuneCodeIsRejected() throws Exception {
    String token = products.newSellerToken();

    putLocation(token, "{\"provinceCode\":\"" + HANOI + "\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void nonSellerLocationIsForbidden() throws Exception {
    String token = products.newUserToken();

    putLocation(token, locationBody(HANOI, BA_DINH))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
  }

  @Test
  void locationWithoutTokenIsUnauthorized() throws Exception {
    mockMvc.perform(get(SELLER_LOCATION_PATH))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
    mockMvc.perform(put(SELLER_LOCATION_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content(locationBody(HANOI, BA_DINH)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
  }

  private ResultActions getLocation(String token) throws Exception {
    return mockMvc.perform(get(SELLER_LOCATION_PATH)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token)));
  }

  private ResultActions putLocation(String token, String body) throws Exception {
    return mockMvc.perform(put(SELLER_LOCATION_PATH)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
        .contentType(MediaType.APPLICATION_JSON)
        .content(body));
  }

  private static String locationBody(String provinceCode, String communeCode) {
    return "{\"provinceCode\":\"" + provinceCode + "\",\"communeCode\":\"" + communeCode + "\"}";
  }

  private static String longText() {
    return String.format("%" + (ValidationLimits.KEY_MAX + 1) + "s", "").replace(' ', 'A');
  }
}
