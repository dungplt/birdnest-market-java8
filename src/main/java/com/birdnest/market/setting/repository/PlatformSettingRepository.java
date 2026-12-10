package com.birdnest.market.setting.repository;

import com.birdnest.market.setting.entity.PlatformSetting;
import java.util.List;
import javax.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/** Data access for {@link PlatformSetting}. */
public interface PlatformSettingRepository extends JpaRepository<PlatformSetting, String> {

  /**
   * Reads all settings with a write lock. The rows come in key order, so two writers take the
   * locks in the same order and cannot deadlock.
   *
   * @return all settings, sorted by key
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select s from PlatformSetting s order by s.settingKey")
  List<PlatformSetting> findAllForUpdate();
}
