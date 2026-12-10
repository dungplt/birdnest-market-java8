package com.birdnest.market.setting;

import static com.birdnest.market.setting.SettingTestData.body;
import static com.birdnest.market.setting.SettingTestData.item;
import static com.birdnest.market.setting.SettingTestData.num;
import static com.birdnest.market.setting.SettingTestData.settingOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.setting.entity.PlatformSetting;
import com.birdnest.market.setting.repository.PlatformSettingRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Flow test of flow 3: the admin lists the settings, changes the deposit pair, and then sends a
 * pair that does not add up to 100. It checks the database rows after each step.
 */
class PlatformSettingFlowTest extends PostgresTestBase {

  private static final String SETTINGS_PATH = "/api/admin/settings";
  private static final String ME_PATH = "/api/accounts/me";
  private static final String ACCESS_TOKEN = "accessToken";
  private static final String DEPOSIT_SELLER = "deposit_seller_pct";
  private static final String DEPOSIT_PLATFORM = "deposit_platform_pct";
  private static final String VALUE = "value";
  private static final int SELLER_SEED = 80;
  private static final int PLATFORM_SEED = 20;
  private static final int SELLER_SHARE = 70;
  private static final int PLATFORM_SHARE = 30;
  private static final int OTHER_PLATFORM = 20;
  private static final int SETTING_COUNT = 6;

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final PlatformSettingRepository settings;
  private final JdbcTemplate jdbc;

  @Autowired
  PlatformSettingFlowTest(MockMvc mockMvc, ApiTestSupport support,
      PlatformSettingRepository settings, JdbcTemplate jdbc) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.settings = settings;
    this.jdbc = jdbc;
  }

  @AfterEach
  void resetSettings() {
    SettingTestData.reset(jdbc);
  }

  @Test
  void adminChangesDepositPair() throws Exception {
    String admin = support.createAdmin().get("accessToken").asText();

    // 1. The admin lists the settings: 200 with six keys, and the rows hold 80 and 20.
    MvcResult listed = mockMvc.perform(get(SETTINGS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(admin)))
        .andExpect(status().isOk())
        .andReturn();
    assertEquals(SETTING_COUNT, support.readJson(listed).size());
    assertEquals(SELLER_SEED, rowOf(DEPOSIT_SELLER).getSettingValue().intValue());
    assertEquals(PLATFORM_SEED, rowOf(DEPOSIT_PLATFORM).getSettingValue().intValue());

    // 2. The admin sets the seller part to 70: 200, the platform part is 30, and both rows
    // hold the admin and a time.
    MvcResult changed = mockMvc.perform(put(SETTINGS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(admin))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body(item(DEPOSIT_SELLER, num(SELLER_SHARE)))))
        .andExpect(status().isOk())
        .andReturn();
    JsonNode changedBody = support.readJson(changed);
    assertEquals(PLATFORM_SHARE,
        settingOf(changedBody, DEPOSIT_PLATFORM).get(VALUE).asLong());
    PlatformSetting seller = rowOf(DEPOSIT_SELLER);
    PlatformSetting platform = rowOf(DEPOSIT_PLATFORM);
    assertEquals(SELLER_SHARE, seller.getSettingValue().intValue());
    assertEquals(PLATFORM_SHARE, platform.getSettingValue().intValue());
    assertEquals(idOf(admin), seller.getUpdatedBy().longValue());
    assertEquals(idOf(admin), platform.getUpdatedBy().longValue());
    assertNotNull(seller.getUpdatedAt());

    // 3. The admin sends 70 and 20 (sum 90): 400 SET-003, and the rows keep 70 and 30.
    mockMvc.perform(put(SETTINGS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(admin))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body(item(DEPOSIT_SELLER, num(SELLER_SHARE)),
                item(DEPOSIT_PLATFORM, num(OTHER_PLATFORM)))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("SET-003"));
    assertEquals(SELLER_SHARE, rowOf(DEPOSIT_SELLER).getSettingValue().intValue());
    assertEquals(PLATFORM_SHARE, rowOf(DEPOSIT_PLATFORM).getSettingValue().intValue());
  }

  private PlatformSetting rowOf(String key) {
    return settings.findById(key)
        .orElseThrow(() -> new AssertionError("Setting row not found: " + key));
  }

  private long idOf(String token) throws Exception {
    MvcResult result = mockMvc.perform(get(ME_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isOk())
        .andReturn();
    return support.readJson(result).get("id").asLong();
  }
}
