package com.birdnest.market.account.service;

import com.birdnest.market.account.dto.SellerRequestResponse;
import com.birdnest.market.account.dto.SubmitSellerRequest;
import com.birdnest.market.common.PageResponse;

/** Seller requests: a user submits one, an admin approves or rejects it. */
public interface SellerRequestService {

  /**
   * Submits a seller request for a user who is not a seller and has no pending request.
   *
   * @param userId id of the user
   * @param request the business name and note
   * @return the new request
   */
  SellerRequestResponse submit(Long userId, SubmitSellerRequest request);

  /**
   * Returns the newest seller request of a user.
   *
   * @param userId id of the user
   * @return the newest request
   */
  SellerRequestResponse getOwn(Long userId);

  /**
   * Returns one page of seller requests with the given status, oldest first.
   *
   * @param status the status name, or null for PENDING
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page of requests
   */
  PageResponse<SellerRequestResponse> list(String status, Integer page, Integer size);

  /**
   * Approves a pending request and sets the seller flag of the user.
   *
   * @param reviewerId id of the admin
   * @param requestId id of the request
   * @return the request after the change
   */
  SellerRequestResponse approve(Long reviewerId, Long requestId);

  /**
   * Rejects a pending request with a reason.
   *
   * @param reviewerId id of the admin
   * @param requestId id of the request
   * @param reason why the request is rejected
   * @return the request after the change
   */
  SellerRequestResponse reject(Long reviewerId, Long requestId, String reason);
}
