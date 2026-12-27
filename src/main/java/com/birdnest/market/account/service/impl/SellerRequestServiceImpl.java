package com.birdnest.market.account.service.impl;

import com.birdnest.market.account.dto.SellerRequestResponse;
import com.birdnest.market.account.dto.SubmitSellerRequest;
import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.SellerRequest;
import com.birdnest.market.account.entity.SellerRequestStatus;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.account.repository.SellerRequestRepository;
import com.birdnest.market.account.service.AccountService;
import com.birdnest.market.account.service.SellerRequestService;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.PageResponse;
import com.birdnest.market.common.Paging;
import java.time.Clock;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Seller requests: a user submits one, an admin approves or rejects it. */
@Service
public class SellerRequestServiceImpl implements SellerRequestService {

  private final SellerRequestRepository requests;
  private final AppUserRepository users;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param requests data access for seller requests
   * @param users data access for users
   * @param clock the clock for all times
   */
  public SellerRequestServiceImpl(SellerRequestRepository requests, AppUserRepository users,
      Clock clock) {
    this.requests = requests;
    this.users = users;
    this.clock = clock;
  }

  /**
   * Submits a seller request for a user who is not a seller and has no pending request.
   *
   * @param userId id of the user
   * @param request the business name and note
   * @return the new request
   */
  @Transactional
  @Override
  public SellerRequestResponse submit(Long userId, SubmitSellerRequest request) {
    AppUser user = users.findById(userId)
        .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    if (user.isSeller()) {
      throw new BusinessException(ErrorCode.ALREADY_SELLER);
    }
    if (requests.existsByUserIdAndStatus(userId, SellerRequestStatus.PENDING)) {
      throw new BusinessException(ErrorCode.SELLER_REQUEST_PENDING);
    }
    SellerRequest row = new SellerRequest();
    row.setUserId(userId);
    row.setBusinessName(request.getBusinessName());
    row.setNote(request.getNote() == null ? "" : request.getNote());
    row.setStatus(SellerRequestStatus.PENDING);
    row.setCreatedAt(Instant.now(clock));
    return SellerRequestResponse.from(requests.save(row));
  }

  /**
   * Returns the newest seller request of a user.
   *
   * @param userId id of the user
   * @return the newest request
   */
  @Override
  public SellerRequestResponse getOwn(Long userId) {
    return requests.findFirstByUserIdOrderByIdDesc(userId)
        .map(SellerRequestResponse::from)
        .orElseThrow(() -> new BusinessException(ErrorCode.SELLER_REQUEST_NOT_FOUND));
  }

  /**
   * Returns one page of seller requests with the given status, oldest first.
   *
   * @param status the status name, or null for PENDING
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page of requests
   */
  @PreAuthorize(AccountServiceImpl.ADMIN_ONLY)
  @Override
  public PageResponse<SellerRequestResponse> list(String status, Integer page, Integer size) {
    Page<SellerRequest> result = requests.findByStatus(parseStatus(status),
        Paging.of(page, size, Sort.by(Sort.Direction.ASC, "createdAt")));
    return PageResponse.from(result.map(SellerRequestResponse::from));
  }

  /**
   * Approves a pending request and sets the seller flag of the user.
   *
   * @param reviewerId id of the admin
   * @param requestId id of the request
   * @return the request after the change
   */
  @PreAuthorize(AccountServiceImpl.ADMIN_ONLY)
  @Transactional
  @Override
  public SellerRequestResponse approve(Long reviewerId, Long requestId) {
    SellerRequest row = findPending(requestId);
    Instant now = Instant.now(clock);
    row.setStatus(SellerRequestStatus.APPROVED);
    row.setReviewedBy(reviewerId);
    row.setReviewedAt(now);
    AppUser user = users.findById(row.getUserId())
        .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    user.setSeller(true);
    user.setUpdatedAt(now);
    return SellerRequestResponse.from(row);
  }

  /**
   * Rejects a pending request with a reason.
   *
   * @param reviewerId id of the admin
   * @param requestId id of the request
   * @param reason why the request is rejected
   * @return the request after the change
   */
  @PreAuthorize(AccountServiceImpl.ADMIN_ONLY)
  @Transactional
  @Override
  public SellerRequestResponse reject(Long reviewerId, Long requestId, String reason) {
    SellerRequest row = findPending(requestId);
    row.setStatus(SellerRequestStatus.REJECTED);
    row.setRejectReason(reason);
    row.setReviewedBy(reviewerId);
    row.setReviewedAt(Instant.now(clock));
    return SellerRequestResponse.from(row);
  }

  private SellerRequest findPending(Long requestId) {
    SellerRequest row = requests.findById(requestId)
        .orElseThrow(() -> new BusinessException(ErrorCode.SELLER_REQUEST_NOT_FOUND));
    if (row.getStatus() != SellerRequestStatus.PENDING) {
      throw new BusinessException(ErrorCode.SELLER_REQUEST_NOT_PENDING);
    }
    return row;
  }

  private static SellerRequestStatus parseStatus(String status) {
    if (status == null) {
      return SellerRequestStatus.PENDING;
    }
    try {
      return SellerRequestStatus.valueOf(status);
    } catch (IllegalArgumentException ex) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }
  }
}
