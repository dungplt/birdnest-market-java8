package com.birdnest.market.setting.service;

import com.birdnest.market.setting.dto.SettingResponse;
import com.birdnest.market.setting.dto.SettingUpdateRequest;
import java.util.List;

/** Platform settings: the list and the update, for the ADMIN only. */
public interface PlatformSettingService {

  /**
   * Returns all settings, sorted by key.
   *
   * @return the settings
   */
  List<SettingResponse> list();

  /**
   * Updates one or more settings in one transaction. All items are checked before any write. One
   * deposit value sets the other to 100 minus it.
   *
   * @param callerId ID of the admin who makes the change
   * @param request the items to set
   * @return all settings, sorted by key, after the change
   */
  List<SettingResponse> update(Long callerId, SettingUpdateRequest request);
}
