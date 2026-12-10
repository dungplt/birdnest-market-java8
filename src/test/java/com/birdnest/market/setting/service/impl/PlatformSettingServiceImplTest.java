package com.birdnest.market.setting.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.setting.dto.SettingItem;
import com.birdnest.market.setting.dto.SettingResponse;
import com.birdnest.market.setting.dto.SettingUpdateRequest;
import com.birdnest.market.setting.entity.PlatformSetting;
import com.birdnest.market.setting.entity.SettingKey;
import com.birdnest.market.setting.repository.PlatformSettingRepository;
import com.birdnest.market.setting.service.PlatformSettingService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Unit tests of the platform setting rules, with mocks and no Spring context. */
class PlatformSettingServiceImplTest {

  private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");
  private static final long ADMIN_ID = 8L;
  private static final String UNKNOWN_KEY = "no_such_setting";
  private static final String DEPOSIT_SELLER = SettingKey.DEPOSIT_SELLER_PCT.getCode();
  private static final String DEPOSIT_PLATFORM = SettingKey.DEPOSIT_PLATFORM_PCT.getCode();
  private static final String PRE_PAY = SettingKey.PRE_PAY_PCT.getCode();
  private static final String DAYS = SettingKey.ORDER_CONFIRM_TIMEOUT_DAYS.getCode();
  private static final String FIRST_KEY_SORTED = "cleaning_loss_pct";
  private static final int SELLER_SEED = 80;
  private static final int PLATFORM_SEED = 20;
  private static final int SELLER_SHARE = 70;
  private static final int PLATFORM_SHARE = 30;
  private static final int PRE_PAY_VALUE = 10;
  private static final int DAYS_ZERO = 0;
  private static final int DAYS_OVER_MAX = 366;
  private static final int PERCENT_OVER_MAX = 101;
  private static final int PERCENT_UNDER_MIN = -1;

  private final PlatformSettingRepository settings = mock(PlatformSettingRepository.class);
  private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
  private final PlatformSettingService service = new PlatformSettingServiceImpl(settings, clock);

  @Test
  void listReturnsSettingsSortedByKey() {
    when(settings.findAll()).thenReturn(seedRows());
    List<SettingResponse> list = service.list();
    assertEquals(SettingKey.values().length, list.size());
    assertEquals(FIRST_KEY_SORTED, list.get(0).getKey());
  }

  @Test
  void updateRejectsUnknownKeyWithoutWriting() {
    assertUpdateFails(ErrorCode.SETTING_NOT_FOUND, item(UNKNOWN_KEY, num(PRE_PAY_VALUE)));
    verify(settings, never()).findAllForUpdate();
  }

  @Test
  void updateRejectsRepeatedKey() {
    assertUpdateFails(ErrorCode.VALIDATION_FAILED,
        item(PRE_PAY, num(PRE_PAY_VALUE)), item(PRE_PAY, num(PRE_PAY_VALUE)));
    verify(settings, never()).findAllForUpdate();
  }

  @Test
  void updateRejectsBadValuesWithoutWriting() {
    assertUpdateFails(ErrorCode.SETTING_VALUE_INVALID, item(DAYS, num(DAYS_ZERO)));
    assertUpdateFails(ErrorCode.SETTING_VALUE_INVALID, item(DAYS, num(DAYS_OVER_MAX)));
    assertUpdateFails(ErrorCode.SETTING_VALUE_INVALID, item(PRE_PAY, num(PERCENT_OVER_MAX)));
    assertUpdateFails(ErrorCode.SETTING_VALUE_INVALID, item(PRE_PAY, num(PERCENT_UNDER_MIN)));
    assertUpdateFails(ErrorCode.SETTING_VALUE_INVALID,
        item(PRE_PAY, new BigDecimal("1.5")));
    assertUpdateFails(ErrorCode.SETTING_VALUE_INVALID, item(PRE_PAY, null));
    verify(settings, never()).findAllForUpdate();
  }

  @Test
  void updateDerivesPlatformPartFromSellerPart() {
    List<PlatformSetting> rows = seedRows();
    when(settings.findAllForUpdate()).thenReturn(rows);

    service.update(ADMIN_ID, request(item(DEPOSIT_SELLER, num(SELLER_SHARE))));

    PlatformSetting seller = rowOf(rows, DEPOSIT_SELLER);
    PlatformSetting platform = rowOf(rows, DEPOSIT_PLATFORM);
    assertEquals(SELLER_SHARE, seller.getSettingValue().intValue());
    assertEquals(PLATFORM_SHARE, platform.getSettingValue().intValue());
    assertEquals(ADMIN_ID, seller.getUpdatedBy().longValue());
    assertEquals(ADMIN_ID, platform.getUpdatedBy().longValue());
    assertEquals(NOW, seller.getUpdatedAt());
    assertEquals(NOW, platform.getUpdatedAt());
  }

  @Test
  void updateDerivesSellerPartFromPlatformPart() {
    List<PlatformSetting> rows = seedRows();
    when(settings.findAllForUpdate()).thenReturn(rows);

    service.update(ADMIN_ID, request(item(DEPOSIT_PLATFORM, num(PLATFORM_SHARE))));

    assertEquals(SELLER_SHARE, rowOf(rows, DEPOSIT_SELLER).getSettingValue().intValue());
    assertEquals(PLATFORM_SHARE, rowOf(rows, DEPOSIT_PLATFORM).getSettingValue().intValue());
  }

  @Test
  void updateRejectsDepositPairNotHundredWithoutWriting() {
    assertUpdateFails(ErrorCode.DEPOSIT_SUM_INVALID,
        item(DEPOSIT_SELLER, num(SELLER_SHARE)), item(DEPOSIT_PLATFORM, num(PLATFORM_SEED)));
    verify(settings, never()).findAllForUpdate();
  }

  @Test
  void updateChangesOnlyGivenRowsWhenNoDepositValue() {
    List<PlatformSetting> rows = seedRows();
    when(settings.findAllForUpdate()).thenReturn(rows);

    service.update(ADMIN_ID, request(item(PRE_PAY, num(PRE_PAY_VALUE))));

    PlatformSetting prePay = rowOf(rows, PRE_PAY);
    assertEquals(PRE_PAY_VALUE, prePay.getSettingValue().intValue());
    assertEquals(ADMIN_ID, prePay.getUpdatedBy().longValue());
    PlatformSetting seller = rowOf(rows, DEPOSIT_SELLER);
    assertEquals(SELLER_SEED, seller.getSettingValue().intValue());
    assertNull(seller.getUpdatedBy());
  }

  private void assertUpdateFails(ErrorCode code, SettingItem... items) {
    BusinessException error = assertThrows(BusinessException.class,
        () -> service.update(ADMIN_ID, request(items)));
    assertEquals(code, error.getErrorCode());
  }

  private static SettingItem item(String key, BigDecimal value) {
    SettingItem item = new SettingItem();
    item.setKey(key);
    item.setValue(value);
    return item;
  }

  private static BigDecimal num(long value) {
    return BigDecimal.valueOf(value);
  }

  private static SettingUpdateRequest request(SettingItem... items) {
    SettingUpdateRequest request = new SettingUpdateRequest();
    request.setItems(Arrays.asList(items));
    return request;
  }

  private static PlatformSetting rowOf(List<PlatformSetting> rows, String key) {
    for (PlatformSetting row : rows) {
      if (row.getSettingKey().equals(key)) {
        return row;
      }
    }
    throw new AssertionError("Row not found: " + key);
  }

  private static List<PlatformSetting> seedRows() {
    List<PlatformSetting> rows = new ArrayList<>();
    for (SettingKey key : SettingKey.values()) {
      PlatformSetting row = new PlatformSetting();
      row.setSettingKey(key.getCode());
      row.setSettingValue(seedValue(key));
      rows.add(row);
    }
    return rows;
  }

  private static Integer seedValue(SettingKey key) {
    if (key == SettingKey.DEPOSIT_SELLER_PCT) {
      return SELLER_SEED;
    }
    if (key == SettingKey.DEPOSIT_PLATFORM_PCT) {
      return PLATFORM_SEED;
    }
    return null;
  }
}
