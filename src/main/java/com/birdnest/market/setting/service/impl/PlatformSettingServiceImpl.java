package com.birdnest.market.setting.service.impl;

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
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Platform settings: the list and the update, for the ADMIN only. */
@Service
public class PlatformSettingServiceImpl implements PlatformSettingService {

  private static final String ADMIN_ONLY = "hasRole('ADMIN')";
  private static final Comparator<PlatformSetting> BY_KEY =
      Comparator.comparing(PlatformSetting::getSettingKey);

  private final PlatformSettingRepository settings;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param settings data access for the settings
   * @param clock the clock for all times
   */
  public PlatformSettingServiceImpl(PlatformSettingRepository settings, Clock clock) {
    this.settings = settings;
    this.clock = clock;
  }

  /**
   * Returns all settings, sorted by key.
   *
   * @return the settings
   */
  @PreAuthorize(ADMIN_ONLY)
  @Override
  public List<SettingResponse> list() {
    return toResponses(settings.findAll());
  }

  /**
   * Updates one or more settings in one transaction. All items are checked before any write. One
   * deposit value sets the other to 100 minus it.
   *
   * @param callerId ID of the admin who makes the change
   * @param request the items to set
   * @return all settings, sorted by key, after the change
   */
  @PreAuthorize(ADMIN_ONLY)
  @Transactional
  @Override
  public List<SettingResponse> update(Long callerId, SettingUpdateRequest request) {
    Map<String, Integer> values = checkedValues(request.getItems());
    completeDepositPair(values);
    Instant now = Instant.now(clock);
    // Sorted by key in the query, so the row locks are taken in one order.
    List<PlatformSetting> rows = settings.findAllForUpdate();
    for (PlatformSetting row : rows) {
      Integer value = values.get(row.getSettingKey());
      if (value != null) {
        row.setSettingValue(value);
        row.setUpdatedBy(callerId);
        row.setUpdatedAt(now);
      }
    }
    return toResponses(rows);
  }

  private static Map<String, Integer> checkedValues(List<SettingItem> items) {
    Map<String, Integer> values = new HashMap<>();
    for (SettingItem item : items) {
      SettingKey key = SettingKey.ofCode(item.getKey());
      if (values.containsKey(key.getCode())) {
        throw new BusinessException(ErrorCode.VALIDATION_FAILED);
      }
      values.put(key.getCode(), checkedValue(key, item.getValue()));
    }
    return values;
  }

  private static int checkedValue(SettingKey key, BigDecimal value) {
    if (value == null
        || value.compareTo(BigDecimal.valueOf(key.getMin())) < 0
        || value.compareTo(BigDecimal.valueOf(key.getMax())) > 0
        || value.remainder(BigDecimal.ONE).signum() != 0) {
      throw new BusinessException(ErrorCode.SETTING_VALUE_INVALID);
    }
    return value.intValueExact();
  }

  private static void completeDepositPair(Map<String, Integer> values) {
    String seller = SettingKey.DEPOSIT_SELLER_PCT.getCode();
    String platform = SettingKey.DEPOSIT_PLATFORM_PCT.getCode();
    Integer sellerValue = values.get(seller);
    Integer platformValue = values.get(platform);
    if (sellerValue != null && platformValue != null) {
      if ((sellerValue + platformValue) != SettingKey.Bounds.DEPOSIT_TOTAL) {
        throw new BusinessException(ErrorCode.DEPOSIT_SUM_INVALID);
      }
    } else if (sellerValue != null) {
      values.put(platform, SettingKey.Bounds.DEPOSIT_TOTAL - sellerValue);
    } else if (platformValue != null) {
      values.put(seller, SettingKey.Bounds.DEPOSIT_TOTAL - platformValue);
    }
  }

  private static List<SettingResponse> toResponses(List<PlatformSetting> rows) {
    return rows.stream()
        .sorted(BY_KEY)
        .map(SettingResponse::from)
        .collect(Collectors.toList());
  }
}
