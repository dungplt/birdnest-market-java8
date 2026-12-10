package com.birdnest.market.setting.dto;

import com.birdnest.market.setting.entity.PlatformSetting;
import java.time.Instant;

/** A platform setting in the API format. The value, the admin, and the time can be null. */
public class SettingResponse {

  private final String key;
  private final Integer value;
  private final Long updatedBy;
  private final Instant updatedAt;

  /**
   * Creates the response.
   *
   * @param key the setting key
   * @param value the value, or null when not set
   * @param updatedBy the ID of the admin who changed it last, or null
   * @param updatedAt the time of the last change, or null
   */
  public SettingResponse(String key, Integer value, Long updatedBy, Instant updatedAt) {
    this.key = key;
    this.value = value;
    this.updatedBy = updatedBy;
    this.updatedAt = updatedAt;
  }

  /**
   * Converts a setting entity to the API format.
   *
   * @param setting the setting
   * @return the response
   */
  public static SettingResponse from(PlatformSetting setting) {
    return new SettingResponse(setting.getSettingKey(), setting.getSettingValue(),
        setting.getUpdatedBy(), setting.getUpdatedAt());
  }

  public String getKey() {
    return key;
  }

  public Integer getValue() {
    return value;
  }

  public Long getUpdatedBy() {
    return updatedBy;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
