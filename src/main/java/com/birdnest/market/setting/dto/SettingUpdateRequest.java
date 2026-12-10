package com.birdnest.market.setting.dto;

import java.util.List;
import javax.validation.Valid;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;

/** Body of a settings update: one or more items. */
public class SettingUpdateRequest {

  @NotEmpty
  private List<@Valid @NotNull SettingItem> items;

  public List<SettingItem> getItems() {
    return items;
  }

  public void setItems(List<SettingItem> items) {
    this.items = items;
  }
}
