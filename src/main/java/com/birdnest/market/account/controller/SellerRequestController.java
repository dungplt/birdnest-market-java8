package com.birdnest.market.account.controller;

import com.birdnest.market.account.dto.SellerRequestResponse;
import com.birdnest.market.account.dto.SubmitSellerRequest;
import com.birdnest.market.account.service.SellerRequestService;
import javax.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints for a user to request the seller role and to read the own request. */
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

  /**
   * Returns the newest seller request of the caller.
   *
   * @param jwt the access token of the caller
   * @return the newest request
   */
  @GetMapping("/me")
  public SellerRequestResponse getOwn(@AuthenticationPrincipal Jwt jwt) {
    return sellerRequestService.getOwn(Long.valueOf(jwt.getSubject()));
  }
}
