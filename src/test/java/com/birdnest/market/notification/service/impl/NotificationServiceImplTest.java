package com.birdnest.market.notification.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.notification.repository.NotificationRepository;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

/** Unit tests of the page rule of {@link NotificationServiceImpl}. */
class NotificationServiceImplTest {

  private static final long USER_ID = 1L;

  private final NotificationRepository notifications = mock(NotificationRepository.class);
  private final NotificationServiceImpl service = new NotificationServiceImpl(notifications);

  @Test
  void missingPageAndSizeUseTheDefaults() {
    PageRequest defaults =
        PageRequest.of(ValidationLimits.PAGE_DEFAULT, ValidationLimits.PAGE_SIZE_DEFAULT);
    when(notifications.findOwnPage(USER_ID, defaults))
        .thenReturn(new PageImpl<>(Collections.emptyList(), defaults, 0));

    assertEquals(0, service.listOwn(USER_ID, null, null).getItems().size());
  }

  @Test
  void sizeAboveTheMaximumIsRefused() {
    BusinessException failure = assertThrows(BusinessException.class,
        () -> service.listOwn(USER_ID, 0, ValidationLimits.PAGE_SIZE_MAX + 1));

    assertEquals(ErrorCode.VALIDATION_FAILED, failure.getErrorCode());
    verifyNoInteractions(notifications);
  }
}
