package com.birdnest.market.account.service;

import com.birdnest.market.account.dto.ChangePasswordRequest;
import com.birdnest.market.account.dto.ProfileResponse;
import com.birdnest.market.account.dto.RegisterRequest;
import com.birdnest.market.account.dto.UpdateProfileRequest;
import com.birdnest.market.common.PageResponse;

/** Profile, password, and admin tools for user accounts. */
public interface AccountService {

  /**
   * Registers a user with the USER role. The body has no role, seller, or locked field to read.
   *
   * @param request the phone, password, name, and address
   * @return the new profile
   */
  ProfileResponse register(RegisterRequest request);

  /**
   * Returns the profile of a user.
   *
   * @param userId id of the user
   * @return the profile
   */
  ProfileResponse me(Long userId);

  /**
   * Changes the name and address of a user.
   *
   * @param userId id of the user
   * @param request the new name and address
   * @return the profile after the change
   */
  ProfileResponse updateProfile(Long userId, UpdateProfileRequest request);

  /**
   * Changes the password of a user and revokes all refresh tokens of the user.
   *
   * @param userId id of the user
   * @param request the old and new password
   */
  void changePassword(Long userId, ChangePasswordRequest request);

  /**
   * Returns one page of users, sorted by ID.
   *
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page of profiles
   */
  PageResponse<ProfileResponse> listUsers(Integer page, Integer size);

  /**
   * Locks a user. An admin cannot lock the own account.
   *
   * @param callerId id of the admin
   * @param userId id of the user to lock
   * @return the profile after the change
   */
  ProfileResponse lock(Long callerId, Long userId);

  /**
   * Unlocks a user.
   *
   * @param userId id of the user to unlock
   * @return the profile after the change
   */
  ProfileResponse unlock(Long userId);

  /**
   * Changes the role of a user. An admin cannot change the role of the own account.
   *
   * @param callerId id of the admin
   * @param userId id of the user
   * @param role the new role name, USER or ADMIN
   * @return the profile after the change
   */
  ProfileResponse changeRole(Long callerId, Long userId, String role);

  /**
   * Removes the seller flag of a user. The user must be a seller. The open orders of the seller
   * are handled in the same transaction, and the buyers and the seller get a notification.
   *
   * @param userId id of the user
   * @param reason the reason text, sent in the notifications
   * @return the profile after the change
   */
  ProfileResponse revokeSeller(Long userId, String reason);
}
