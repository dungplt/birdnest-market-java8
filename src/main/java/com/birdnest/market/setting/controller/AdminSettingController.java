package com.birdnest.market.setting.controller;

import com.birdnest.market.setting.dto.SettingResponse;
import com.birdnest.market.setting.dto.SettingUpdateRequest;
import com.birdnest.market.setting.service.PlatformSettingService;
import java.util.List;
import javax.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin tools for the platform settings. Access is limited to ADMIN by the security rules. */
@RestController
@RequestMapping("/api/admin/settings")
public class AdminSettingController {

  private final PlatformSettingService platformSettingService;

  /**
   * Creates the controller.
   *
   * @param platformSettingService the setting logic
   */
  public AdminSettingController(PlatformSettingService platformSettingService) {
    this.platformSettingService = platformSettingService;
  }

  /**
   * Lists all platform settings.
   *
   * @return the settings, sorted by key
   */
  @GetMapping
  public List<SettingResponse> list() {
    return platformSettingService.list();
  }

  /**
   * Updates one or more platform settings in one request.
   *
   * @param jwt the access token of the admin
   * @param request the items to set
   * @return all settings, sorted by key, after the change
   */
  @PutMapping
  public List<SettingResponse> update(@AuthenticationPrincipal Jwt jwt,
      @Valid @RequestBody SettingUpdateRequest request) {
    return platformSettingService.update(Long.valueOf(jwt.getSubject()), request);
  }
}
