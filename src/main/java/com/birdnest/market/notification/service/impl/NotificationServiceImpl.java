package com.birdnest.market.notification.service.impl;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.PageResponse;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.notification.dto.NotificationResponse;
import com.birdnest.market.notification.entity.Notification;
import com.birdnest.market.notification.repository.NotificationRepository;
import com.birdnest.market.notification.service.NotificationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads the notifications of a user. */
@Service
public class NotificationServiceImpl implements NotificationService {

  private final NotificationRepository notifications;

  /**
   * Creates the service.
   *
   * @param notifications data access for notifications
   */
  public NotificationServiceImpl(NotificationRepository notifications) {
    this.notifications = notifications;
  }

  /**
   * Returns one page of the notifications of a user, newest first. Only the rows of the user.
   *
   * @param userId the user ID
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page of notifications
   */
  @Transactional(readOnly = true)
  @Override
  public PageResponse<NotificationResponse> listOwn(Long userId, Integer page, Integer size) {
    Page<Notification> found = notifications.findOwnPage(userId, pageOf(page, size));
    return PageResponse.from(found.map(NotificationResponse::from));
  }

  /** Same rule as the order list: page from 0, size 1 to the maximum. */
  private static PageRequest pageOf(Integer page, Integer size) {
    int pageIndex = page == null ? ValidationLimits.PAGE_DEFAULT : page;
    int pageSize = size == null ? ValidationLimits.PAGE_SIZE_DEFAULT : size;
    if (pageIndex < ValidationLimits.PAGE_DEFAULT || pageSize < 1
        || pageSize > ValidationLimits.PAGE_SIZE_MAX) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }
    return PageRequest.of(pageIndex, pageSize);
  }
}
