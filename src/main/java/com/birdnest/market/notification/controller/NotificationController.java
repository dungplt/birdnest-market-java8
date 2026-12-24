package com.birdnest.market.notification.controller;

import com.birdnest.market.common.PageResponse;
import com.birdnest.market.notification.dto.NotificationResponse;
import com.birdnest.market.notification.service.NotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Endpoint for the caller to read its own notifications. */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

  private final NotificationService notificationService;

  /**
   * Creates the controller.
   *
   * @param notificationService the notification logic
   */
  public NotificationController(NotificationService notificationService) {
    this.notificationService = notificationService;
  }

  /**
   * Lists the notifications of the caller, newest first.
   *
   * @param jwt the access token of the caller
   * @param page the page index, from 0
   * @param size the page size
   * @return the page of notifications
   */
  @GetMapping
  public PageResponse<NotificationResponse> listOwn(@AuthenticationPrincipal Jwt jwt,
      @RequestParam(value = "page", required = false) Integer page,
      @RequestParam(value = "size", required = false) Integer size) {
    return notificationService.listOwn(Long.valueOf(jwt.getSubject()), page, size);
  }
}
