package com.birdnest.market.setting.controller;

import static com.birdnest.market.setting.SettingTestData.body;
import static com.birdnest.market.setting.SettingTestData.item;
import static com.birdnest.market.setting.SettingTestData.num;
import static com.birdnest.market.setting.SettingTestData.settingOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.setting.SettingTestData;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** API tests of the platform settings: the list and the update, for the ADMIN only. */
class PlatformSettingApiTest extends PostgresTestBase {

  private static final String SETTINGS_PATH = "/api/admin/settings";
  private static final String ME_PATH = "/api/accounts/me";
  private static final String ACCESS_TOKEN = "accessToken";
  private static final String TEST_PASSWORD = "Password#123";
  private static final String ERROR_CODE = "$.code";
  private static final String VALUE = "value";
  private static final String UPDATED_BY = "updatedBy";
  private static final String UPDATED_AT = "updatedAt";
  private static final String DEPOSIT_SELLER = "deposit_seller_pct";
  private static final String DEPOSIT_PLATFORM = "deposit_platform_pct";
  private static final String PRE_PAY = "pre_pay_pct";
  private static final String DAYS = "order_confirm_timeout_days";
  private static final String UNKNOWN_KEY = "no_such_setting";
  private static final String FRACTION = "1.5";
  private static final int SETTING_COUNT = 6;
  private static final long SELLER_SEED = 80L;
  private static final long PLATFORM_SEED = 20L;
  private static final long SELLER_SHARE = 70L;
  private static final long PLATFORM_SHARE = 30L;
  private static final long PRE_PAY_VALUE = 50L;
  private static final long OTHER_PRE_PAY = 10L;
  private static final long DAYS_SEED = 2L;
  private static final long DAYS_VALUE = 7L;
  private static final long DAYS_ZERO = 0L;
  private static final long DAYS_OVER_MAX = 366L;
  private static final long PERCENT_OVER_MAX = 101L;

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final JdbcTemplate jdbc;

  @Autowired
  PlatformSettingApiTest(MockMvc mockMvc, ApiTestSupport support, JdbcTemplate jdbc) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.jdbc = jdbc;
  }

  @AfterEach
  void resetSettings() {
    SettingTestData.reset(jdbc);
  }

  @Test
  void adminListsSixSettings() throws Exception {
    MvcResult result = call(get(SETTINGS_PATH), adminToken())
        .andExpect(status().isOk())
        .andReturn();
    JsonNode body = support.readJson(result);
    assertEquals(SETTING_COUNT, body.size());
    assertEquals(SELLER_SEED, settingOf(body, DEPOSIT_SELLER).get(VALUE).asLong());
    assertEquals(PLATFORM_SEED, settingOf(body, DEPOSIT_PLATFORM).get(VALUE).asLong());
    assertEquals(DAYS_SEED, settingOf(body, DAYS).get(VALUE).asLong());
    assertTrue(settingOf(body, PRE_PAY).get(VALUE).isNull());
    assertTrue(settingOf(body, PRE_PAY).get(UPDATED_BY).isNull());
  }

  @Test
  void adminUpdatesOneSettingWithAudit() throws Exception {
    String admin = adminToken();
    long adminId = idOf(admin);
    MvcResult result = call(putItems(item(PRE_PAY, num(PRE_PAY_VALUE))), admin)
        .andExpect(status().isOk())
        .andReturn();
    JsonNode setting = settingOf(support.readJson(result), PRE_PAY);
    assertEquals(PRE_PAY_VALUE, setting.get(VALUE).asLong());
    assertEquals(adminId, setting.get(UPDATED_BY).asLong());
    assertFalse(setting.get(UPDATED_AT).isNull());
  }

  @Test
  void adminUpdatesSeveralSettings() throws Exception {
    MvcResult result = call(putItems(
        item(DAYS, num(DAYS_VALUE)), item(PRE_PAY, num(PRE_PAY_VALUE))), adminToken())
        .andExpect(status().isOk())
        .andReturn();
    JsonNode body = support.readJson(result);
    assertEquals(SETTING_COUNT, body.size());
    assertEquals(DAYS_VALUE, settingOf(body, DAYS).get(VALUE).asLong());
    assertEquals(PRE_PAY_VALUE, settingOf(body, PRE_PAY).get(VALUE).asLong());
  }

  @Test
  void oneDepositValueSetsTheOther() throws Exception {
    MvcResult result = call(putItems(item(DEPOSIT_SELLER, num(SELLER_SHARE))), adminToken())
        .andExpect(status().isOk())
        .andReturn();
    JsonNode body = support.readJson(result);
    assertEquals(SELLER_SHARE, settingOf(body, DEPOSIT_SELLER).get(VALUE).asLong());
    assertEquals(PLATFORM_SHARE, settingOf(body, DEPOSIT_PLATFORM).get(VALUE).asLong());
  }

  @Test
  void depositPairNotHundredChangesNothing() throws Exception {
    String admin = adminToken();
    putExpectError(admin, HttpStatus.BAD_REQUEST, "SET-003",
        item(DEPOSIT_SELLER, num(SELLER_SHARE)),
        item(DEPOSIT_PLATFORM, num(PLATFORM_SEED)),
        item(PRE_PAY, num(OTHER_PRE_PAY)));
    JsonNode body = readSettings(admin);
    assertEquals(SELLER_SEED, settingOf(body, DEPOSIT_SELLER).get(VALUE).asLong());
    assertEquals(PLATFORM_SEED, settingOf(body, DEPOSIT_PLATFORM).get(VALUE).asLong());
    assertTrue(settingOf(body, PRE_PAY).get(VALUE).isNull());
  }

  @Test
  void badValueChangesNothing() throws Exception {
    String admin = adminToken();
    ObjectNode valid = item(PRE_PAY, num(OTHER_PRE_PAY));
    putExpectError(admin, HttpStatus.BAD_REQUEST, "SET-002", valid,
        item(DAYS, num(DAYS_ZERO)));
    putExpectError(admin, HttpStatus.BAD_REQUEST, "SET-002", valid,
        item(DAYS, num(DAYS_OVER_MAX)));
    putExpectError(admin, HttpStatus.BAD_REQUEST, "SET-002", valid,
        item(DEPOSIT_SELLER, num(PERCENT_OVER_MAX)));
    putExpectError(admin, HttpStatus.BAD_REQUEST, "SET-002", valid,
        item(DAYS, new BigDecimal(FRACTION)));
    putExpectError(admin, HttpStatus.BAD_REQUEST, "SET-002", valid,
        item(DEPOSIT_SELLER, null));
    JsonNode body = readSettings(admin);
    assertTrue(settingOf(body, PRE_PAY).get(VALUE).isNull());
  }

  @Test
  void unknownKeyIsNotFound() throws Exception {
    putExpectError(adminToken(), HttpStatus.NOT_FOUND, "SET-001",
        item(UNKNOWN_KEY, num(OTHER_PRE_PAY)));
  }

  @Test
  void repeatedKeyOrEmptyItemsIsRejected() throws Exception {
    String admin = adminToken();
    putExpectError(admin, HttpStatus.BAD_REQUEST, "COM-001",
        item(PRE_PAY, num(OTHER_PRE_PAY)), item(PRE_PAY, num(PRE_PAY_VALUE)));
    putExpectError(admin, HttpStatus.BAD_REQUEST, "COM-001");
  }

  @Test
  void userCannotReadOrUpdateSettings() throws Exception {
    String user = userToken();
    call(get(SETTINGS_PATH), user)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath(ERROR_CODE).value("AUTH-002"));
    call(putItems(item(PRE_PAY, num(OTHER_PRE_PAY))), user)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath(ERROR_CODE).value("AUTH-002"));
  }

  @Test
  void settingsWithoutTokenIsUnauthorized() throws Exception {
    call(get(SETTINGS_PATH), null)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(ERROR_CODE).value("AUTH-001"));
    call(putItems(item(PRE_PAY, num(OTHER_PRE_PAY))), null)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(ERROR_CODE).value("AUTH-001"));
  }

  @Test
  void nullItemIsRejected() throws Exception {
    call(put(SETTINGS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"items\":[null]}"), adminToken())
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(ERROR_CODE).value("COM-001"));
  }

  @Test
  void settingKeyLongerThanMaximumIsRejected() throws Exception {
    putExpectError(adminToken(), HttpStatus.BAD_REQUEST, "COM-001",
        item(longKey(), num(OTHER_PRE_PAY)));
  }

  @Test
  void unreadableSettingsBodyIsMalformed() throws Exception {
    call(put(SETTINGS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{"), adminToken())
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(ERROR_CODE).value("COM-002"));
  }

  private static String longKey() {
    return String.format("%" + (ValidationLimits.KEY_MAX + 1) + "s", "").replace(' ', 'k');
  }

  private String adminToken() throws Exception {
    return support.createAdmin().get(ACCESS_TOKEN).asText();
  }

  private String userToken() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    return support.login(phone, TEST_PASSWORD).get(ACCESS_TOKEN).asText();
  }

  private long idOf(String token) throws Exception {
    MvcResult result = call(get(ME_PATH), token).andReturn();
    return support.readJson(result).get("id").asLong();
  }

  private JsonNode readSettings(String token) throws Exception {
    MvcResult result = call(get(SETTINGS_PATH), token).andExpect(status().isOk()).andReturn();
    return support.readJson(result);
  }

  private void putExpectError(String token, HttpStatus httpStatus, String code,
      ObjectNode... items) throws Exception {
    call(putItems(items), token)
        .andExpect(status().is(httpStatus.value()))
        .andExpect(jsonPath(ERROR_CODE).value(code));
  }

  private static MockHttpServletRequestBuilder putItems(ObjectNode... items) {
    return put(SETTINGS_PATH)
        .contentType(MediaType.APPLICATION_JSON)
        .content(body(items));
  }

  private ResultActions call(MockHttpServletRequestBuilder request, String token)
      throws Exception {
    if (token != null) {
      request.header("Authorization", support.bearer(token));
    }
    return mockMvc.perform(request);
  }
}
