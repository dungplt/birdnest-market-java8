package com.birdnest.market.account.controller;

import com.birdnest.market.account.dto.ProfileResponse;
import com.birdnest.market.account.dto.RevokeSellerRequest;
import com.birdnest.market.account.dto.RoleChangeRequest;
import com.birdnest.market.account.service.AccountService;
import com.birdnest.market.common.PageResponse;
import javax.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Admin tools for user accounts. Access is limited to ADMIN by the security rules. */
@RestController
@RequestMapping("/api/admin/users")
public class AdminAccountController {

  private final AccountService accountService;

  /**
   * Creates the controller.
   *
   * @param accountService the account logic
   */
  public AdminAccountController(AccountService accountService) {
    this.accountService = accountService;
  }

  /**
   * Lists users, one page at a time.
   *
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page of profiles
   */
  @GetMapping
  public PageResponse<ProfileResponse> listUsers(
      @RequestParam(name = "page", required = false) Integer page,
      @RequestParam(name = "size", required = false) Integer size) {
    return accountService.listUsers(page, size);
  }

  /**
   * Locks a user.
   *
   * @param jwt the access token of the admin
   * @param id the user ID
   * @return the profile after the change
   */
  @PostMapping("/{id}/lock")
  public ProfileResponse lock(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
    return accountService.lock(Long.valueOf(jwt.getSubject()), id);
  }

  /**
   * Unlocks a user.
   *
   * @param id the user ID
   * @return the profile after the change
   */
  @PostMapping("/{id}/unlock")
  public ProfileResponse unlock(@PathVariable("id") Long id) {
    return accountService.unlock(id);
  }

  /**
   * Changes the role of a user.
   *
   * @param jwt the access token of the admin
   * @param id the user ID
   * @param request the new role
   * @return the profile after the change
   */
  @PutMapping("/{id}/role")
  public ProfileResponse changeRole(@AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") Long id, @Valid @RequestBody RoleChangeRequest request) {
    return accountService.changeRole(Long.valueOf(jwt.getSubject()), id, request.getRole());
  }

  /**
   * Removes the seller flag of a user, with a reason for the notifications.
   *
   * @param id the user ID
   * @param request the reason
   * @return the profile after the change
   */
  @PostMapping("/{id}/seller/revoke")
  public ProfileResponse revokeSeller(@PathVariable("id") Long id,
      @Valid @RequestBody RevokeSellerRequest request) {
    return accountService.revokeSeller(id, request.getReason());
  }
}
