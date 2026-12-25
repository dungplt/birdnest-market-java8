package com.birdnest.market.notification.service;

import com.birdnest.market.common.PageResponse;
import com.birdnest.market.notification.dto.NotificationResponse;

/** Reads the notifications of a user. */
public interface NotificationService {

  /**
   * Returns one page of the notifications of a user, newest first. Only the rows of the user.
   *
   * @param userId the user ID
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page of notifications
   */
  PageResponse<NotificationResponse> listOwn(Long userId, Integer page, Integer size);
}
