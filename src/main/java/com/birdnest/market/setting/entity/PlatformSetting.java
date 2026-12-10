package com.birdnest.market.setting.entity;

import java.time.Instant;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/** A platform setting. Maps table {@code platform_setting}. */
@Entity
@Table(name = "platform_setting")
public class PlatformSetting {

  @Id
  @Column(name = "setting_key")
  private String settingKey;

  @Column(name = "setting_value")
  private Integer settingValue;

  @Column(name = "updated_by")
  private Long updatedBy;

  @Column(name = "updated_at")
  private Instant updatedAt;

  /** Creates an empty entity for JPA. */
  public PlatformSetting() {}

  public String getSettingKey() {
    return settingKey;
  }

  public void setSettingKey(String settingKey) {
    this.settingKey = settingKey;
  }

  public Integer getSettingValue() {
    return settingValue;
  }

  public void setSettingValue(Integer settingValue) {
    this.settingValue = settingValue;
  }

  public Long getUpdatedBy() {
    return updatedBy;
  }

  public void setUpdatedBy(Long updatedBy) {
    this.updatedBy = updatedBy;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
  }
}
