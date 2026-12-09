package com.birdnest.market.account.controller;

import com.birdnest.market.account.dto.ChangePasswordRequest;
import com.birdnest.market.account.dto.ProfileResponse;
import com.birdnest.market.account.dto.RegisterRequest;
import com.birdnest.market.account.dto.UpdateProfileRequest;
import com.birdnest.market.account.service.AccountService;
import javax.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Registration, and the profile and password of the caller. */
@RestController
@RequestMapping("/api/accounts")
public class AccountController {

  private final AccountService accountService;

  /**
   * Creates the controller.
   *
   * @param accountService the account logic
   */
  public AccountController(AccountService accountService) {
    this.accountService = accountService;
  }

  /**
   * Registers a new user.
   *
   * @param request the phone, password, name, and address
   * @return the new profile
   */
  @PostMapping("/register")
  @ResponseStatus(HttpStatus.CREATED)
  public ProfileResponse register(@Valid @RequestBody RegisterRequest request) {
    return accountService.register(request);
  }

  /**
   * Returns the profile of the caller.
   *
   * @param jwt the access token of the caller
   * @return the profile
   */
  @GetMapping("/me")
  public ProfileResponse me(@AuthenticationPrincipal Jwt jwt) {
    return accountService.me(callerId(jwt));
  }

  /**
   * Changes the name and address of the caller.
   *
   * @param jwt the access token of the caller
   * @param request the new name and address
   * @return the profile after the change
   */
  @PutMapping("/me")
  public ProfileResponse updateMe(@AuthenticationPrincipal Jwt jwt,
      @Valid @RequestBody UpdateProfileRequest request) {
    return accountService.updateProfile(callerId(jwt), request);
  }

  /**
   * Changes the password of the caller.
   *
   * @param jwt the access token of the caller
   * @param request the old and new password
   */
  @PutMapping("/me/password")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void changePassword(@AuthenticationPrincipal Jwt jwt,
      @Valid @RequestBody ChangePasswordRequest request) {
    accountService.changePassword(callerId(jwt), request);
  }

  private static Long callerId(Jwt jwt) {
    return Long.valueOf(jwt.getSubject());
  }
}
