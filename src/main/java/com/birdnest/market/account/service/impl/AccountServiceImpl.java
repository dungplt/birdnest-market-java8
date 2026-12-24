package com.birdnest.market.account.service.impl;

import com.birdnest.market.account.dto.ChangePasswordRequest;
import com.birdnest.market.account.dto.ProfileResponse;
import com.birdnest.market.account.dto.RegisterRequest;
import com.birdnest.market.account.dto.UpdateProfileRequest;
import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.Role;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.account.service.AccountService;
import com.birdnest.market.auth.service.RefreshTokenService;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.PageResponse;
import com.birdnest.market.common.PhoneNumbers;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.order.service.SellerRevocation;
import java.time.Clock;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Profile, password, and admin tools for user accounts. */
@Service
public class AccountServiceImpl implements AccountService {

  static final String ADMIN_ONLY = "hasRole('ADMIN')";

  private final AppUserRepository users;
  private final PasswordEncoder passwordEncoder;
  private final RefreshTokenService refreshTokens;
  private final SellerRevocation sellerRevocation;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param users data access for users
   * @param passwordEncoder hashes passwords
   * @param refreshTokens revokes the refresh tokens of a user
   * @param sellerRevocation handles the open orders of a revoked seller
   * @param clock the clock for all times
   */
  public AccountServiceImpl(AppUserRepository users, PasswordEncoder passwordEncoder,
      RefreshTokenService refreshTokens, SellerRevocation sellerRevocation, Clock clock) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.refreshTokens = refreshTokens;
    this.sellerRevocation = sellerRevocation;
    this.clock = clock;
  }

  /**
   * Registers a user with the USER role. The body has no role, seller, or locked field to read.
   *
   * @param request the phone, password, name, and address
   * @return the new profile
   */
  @Transactional
  @Override
  public ProfileResponse register(RegisterRequest request) {
    String phone = PhoneNumbers.normalize(request.getPhone());
    if (users.findByPhone(phone).isPresent()) {
      throw new BusinessException(ErrorCode.PHONE_TAKEN);
    }
    Instant now = Instant.now(clock);
    AppUser user = new AppUser();
    user.setPhone(phone);
    user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
    user.setFullName(request.getFullName());
    user.setDefaultAddress(request.getDefaultAddress());
    user.setRole(Role.USER);
    user.setCreatedAt(now);
    user.setUpdatedAt(now);
    return ProfileResponse.from(users.save(user));
  }

  /**
   * Returns the profile of a user.
   *
   * @param userId id of the user
   * @return the profile
   */
  @Override
  public ProfileResponse me(Long userId) {
    return ProfileResponse.from(findUser(userId));
  }

  /**
   * Changes the name and address of a user.
   *
   * @param userId id of the user
   * @param request the new name and address
   * @return the profile after the change
   */
  @Transactional
  @Override
  public ProfileResponse updateProfile(Long userId, UpdateProfileRequest request) {
    AppUser user = findUser(userId);
    user.setFullName(request.getFullName());
    user.setDefaultAddress(request.getDefaultAddress());
    user.setUpdatedAt(Instant.now(clock));
    return ProfileResponse.from(user);
  }

  /**
   * Changes the password of a user and revokes all refresh tokens of the user.
   *
   * @param userId id of the user
   * @param request the old and new password
   */
  @Transactional
  @Override
  public void changePassword(Long userId, ChangePasswordRequest request) {
    AppUser user = findUser(userId);
    if (!passwordEncoder.matches(request.getOldPassword(), user.getPasswordHash())) {
      throw new BusinessException(ErrorCode.OLD_PASSWORD_WRONG);
    }
    user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
    user.setUpdatedAt(Instant.now(clock));
    refreshTokens.revokeAll(userId);
  }

  /**
   * Returns one page of users, sorted by ID.
   *
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page of profiles
   */
  @PreAuthorize(ADMIN_ONLY)
  @Override
  public PageResponse<ProfileResponse> listUsers(Integer page, Integer size) {
    Page<AppUser> result =
        users.findAll(pageOf(page, size, Sort.by(Sort.Direction.ASC, "id")));
    return PageResponse.from(result.map(ProfileResponse::from));
  }

  /**
   * Locks a user. An admin cannot lock the own account.
   *
   * @param callerId id of the admin
   * @param userId id of the user to lock
   * @return the profile after the change
   */
  @PreAuthorize(ADMIN_ONLY)
  @Transactional
  @Override
  public ProfileResponse lock(Long callerId, Long userId) {
    rejectSelf(callerId, userId);
    return setLocked(userId, true);
  }

  /**
   * Unlocks a user.
   *
   * @param userId id of the user to unlock
   * @return the profile after the change
   */
  @PreAuthorize(ADMIN_ONLY)
  @Transactional
  @Override
  public ProfileResponse unlock(Long userId) {
    return setLocked(userId, false);
  }

  /**
   * Changes the role of a user. An admin cannot change the role of the own account.
   *
   * @param callerId id of the admin
   * @param userId id of the user
   * @param role the new role name, USER or ADMIN
   * @return the profile after the change
   */
  @PreAuthorize(ADMIN_ONLY)
  @Transactional
  @Override
  public ProfileResponse changeRole(Long callerId, Long userId, String role) {
    rejectSelf(callerId, userId);
    AppUser user = findUser(userId);
    user.setRole(Role.valueOf(role));
    user.setUpdatedAt(Instant.now(clock));
    return ProfileResponse.from(user);
  }

  /**
   * Removes the seller flag of a user. The user must be a seller. The seller row is locked before
   * any other read of the user, so a seller action that waits for this lock sees the new flag.
   *
   * @param userId id of the user
   * @param reason the reason text, sent in the notifications
   * @return the profile after the change
   */
  @PreAuthorize(ADMIN_ONLY)
  @Transactional
  @Override
  public ProfileResponse revokeSeller(Long userId, String reason) {
    AppUser user = users.lockById(userId)
        .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    if (!user.isSeller()) {
      throw new BusinessException(ErrorCode.NOT_A_SELLER);
    }
    user.setSeller(false);
    user.setUpdatedAt(Instant.now(clock));
    sellerRevocation.onSellerRevoked(userId, reason);
    return ProfileResponse.from(user);
  }

  /**
   * Builds a page request. A null value takes the default. A value outside the limits is an
   * error.
   *
   * @param page the page index, or null
   * @param size the page size, or null
   * @param sort the sort order
   * @return the page request
   */
  static PageRequest pageOf(Integer page, Integer size, Sort sort) {
    int pageIndex = page == null ? ValidationLimits.PAGE_DEFAULT : page;
    int pageSize = size == null ? ValidationLimits.PAGE_SIZE_DEFAULT : size;
    if (pageIndex < ValidationLimits.PAGE_DEFAULT || pageSize < 1
        || pageSize > ValidationLimits.PAGE_SIZE_MAX) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }
    return PageRequest.of(pageIndex, pageSize, sort);
  }

  private ProfileResponse setLocked(Long userId, boolean locked) {
    AppUser user = findUser(userId);
    user.setLocked(locked);
    user.setUpdatedAt(Instant.now(clock));
    return ProfileResponse.from(user);
  }

  private AppUser findUser(Long userId) {
    return users.findById(userId)
        .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
  }

  private static void rejectSelf(Long callerId, Long userId) {
    if (callerId.equals(userId)) {
      throw new BusinessException(ErrorCode.SELF_CHANGE_NOT_ALLOWED);
    }
  }
}
