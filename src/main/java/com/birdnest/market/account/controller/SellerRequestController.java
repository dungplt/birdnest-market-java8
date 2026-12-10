package com.birdnest.market.account.controller;

import com.birdnest.market.account.dto.SellerRequestResponse;
import com.birdnest.market.account.dto.SubmitSellerRequest;
import com.birdnest.market.account.service.SellerRequestService;
import javax.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Endpoint for a user to request the seller role. */
@RestController
@RequestMapping("/api/seller-requests")
public class SellerRequestController {

  private final SellerRequestService sellerRequestService;

  /**
   * Creates the controller.
   *
   * @param sellerRequestService the seller request logic
   */
  public SellerRequestController(SellerRequestService sellerRequestService) {
    this.sellerRequestService = sellerRequestService;
  }

  /**
   * Submits a seller request for the caller.
   *
   * @param jwt the access token of the caller
   * @param request the business name and note
   * @return the new request
   */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public SellerRequestResponse submit(@AuthenticationPrincipal Jwt jwt,
      @Valid @RequestBody SubmitSellerRequest request) {
    return sellerRequestService.submit(Long.valueOf(jwt.getSubject()), request);
  }
}
