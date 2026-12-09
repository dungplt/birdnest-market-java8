package com.birdnest.market.account.controller;

import com.birdnest.market.account.dto.RejectSellerRequest;
import com.birdnest.market.account.dto.SellerRequestResponse;
import com.birdnest.market.account.service.SellerRequestService;
import com.birdnest.market.common.PageResponse;
import javax.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Admin review of seller requests. Access is limited to ADMIN by the security rules. */
@RestController
@RequestMapping("/api/admin/seller-requests")
public class AdminSellerRequestController {

  private final SellerRequestService sellerRequestService;

  /**
   * Creates the controller.
   *
   * @param sellerRequestService the seller request logic
   */
  public AdminSellerRequestController(SellerRequestService sellerRequestService) {
    this.sellerRequestService = sellerRequestService;
  }

  /**
   * Lists seller requests by status. The default status is PENDING.
   *
   * @param status the status name, or null for PENDING
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page of requests
   */
  @GetMapping
  public PageResponse<SellerRequestResponse> list(
      @RequestParam(name = "status", required = false) String status,
      @RequestParam(name = "page", required = false) Integer page,
      @RequestParam(name = "size", required = false) Integer size) {
    return sellerRequestService.list(status, page, size);
  }

  /**
   * Approves a pending request.
   *
   * @param jwt the access token of the admin
   * @param id the request ID
   * @return the request after the change
   */
  @PostMapping("/{id}/approve")
  public SellerRequestResponse approve(@AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") Long id) {
    return sellerRequestService.approve(Long.valueOf(jwt.getSubject()), id);
  }

  /**
   * Rejects a pending request with a reason.
   *
   * @param jwt the access token of the admin
   * @param id the request ID
   * @param request the reason
   * @return the request after the change
   */
  @PostMapping("/{id}/reject")
  public SellerRequestResponse reject(@AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") Long id, @Valid @RequestBody RejectSellerRequest request) {
    return sellerRequestService.reject(Long.valueOf(jwt.getSubject()), id, request.getReason());
  }
}
