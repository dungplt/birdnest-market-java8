package com.birdnest.market.account.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.birdnest.market.account.dto.SellerRequestResponse;
import com.birdnest.market.account.dto.SubmitSellerRequest;
import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.SellerRequest;
import com.birdnest.market.account.entity.SellerRequestStatus;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.account.repository.SellerRequestRepository;
import com.birdnest.market.account.service.SellerRequestService;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Unit tests of the seller request rules, with mocked data access and no Spring context. */
class SellerRequestServiceImplTest {

  private static final Long USER_ID = 7L;
  private static final Long REVIEWER_ID = 1L;
  private static final Long REQUEST_ID = 42L;
  private static final String BUSINESS_NAME = "Nest Shop";
  private static final String NOTE = "Sells bird nests";
  private static final String REASON = "Missing license";
  private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");

  private SellerRequestRepository requests;
  private AppUserRepository users;
  private SellerRequestService service;

  @BeforeEach
  void setUp() {
    requests = mock(SellerRequestRepository.class);
    users = mock(AppUserRepository.class);
    service = new SellerRequestServiceImpl(requests, users,
        Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void approveSetsFlagAndReviewer() {
    SellerRequest row = pendingRow();
    AppUser user = userRow(false);
    when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(row));
    when(users.findById(USER_ID)).thenReturn(Optional.of(user));

    SellerRequestResponse response = service.approve(REVIEWER_ID, REQUEST_ID);

    assertEquals(SellerRequestStatus.APPROVED, response.getStatus());
    assertEquals(REVIEWER_ID, row.getReviewedBy());
    assertEquals(NOW, row.getReviewedAt());
    assertTrue(user.isSeller());
  }

  @Test
  void rejectKeepsFlag() {
    SellerRequest row = pendingRow();
    when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(row));

    SellerRequestResponse response = service.reject(REVIEWER_ID, REQUEST_ID, REASON);

    assertEquals(SellerRequestStatus.REJECTED, response.getStatus());
    assertEquals(REASON, response.getRejectReason());
    assertEquals(REVIEWER_ID, row.getReviewedBy());
    verifyNoInteractions(users);
  }

  @Test
  void submitFailsWhenPendingExists() {
    when(users.findById(USER_ID)).thenReturn(Optional.of(userRow(false)));
    when(requests.existsByUserIdAndStatus(USER_ID, SellerRequestStatus.PENDING))
        .thenReturn(true);
    SubmitSellerRequest request = new SubmitSellerRequest();
    request.setBusinessName(BUSINESS_NAME);
    request.setNote(NOTE);

    BusinessException error = assertThrows(BusinessException.class,
        () -> service.submit(USER_ID, request));

    assertEquals(ErrorCode.SELLER_REQUEST_PENDING, error.getErrorCode());
    verify(requests, never()).save(any(SellerRequest.class));
  }

  private static SellerRequest pendingRow() {
    SellerRequest row = new SellerRequest();
    row.setUserId(USER_ID);
    row.setBusinessName(BUSINESS_NAME);
    row.setNote(NOTE);
    row.setStatus(SellerRequestStatus.PENDING);
    return row;
  }

  private static AppUser userRow(boolean seller) {
    AppUser user = new AppUser();
    user.setSeller(seller);
    return user;
  }
}
