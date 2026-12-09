package com.birdnest.market.account.dto;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.Role;
import java.time.Instant;

/** A user profile in the API format. */
public class ProfileResponse {

  private final Long id;
  private final String phone;
  private final String fullName;
  private final String defaultAddress;
  private final Role role;
  private final boolean seller;
  private final boolean locked;
  private final Instant createdAt;

  /**
   * Creates the profile.
   *
   * @param id the user ID
   * @param phone the phone in the +84 form
   * @param fullName the full name
   * @param defaultAddress the default address
   * @param role the role
   * @param seller true when the user is a seller
   * @param locked true when the account is locked
   * @param createdAt the time of registration
   */
  public ProfileResponse(Long id, String phone, String fullName, String defaultAddress,
      Role role, boolean seller, boolean locked, Instant createdAt) {
    this.id = id;
    this.phone = phone;
    this.fullName = fullName;
    this.defaultAddress = defaultAddress;
    this.role = role;
    this.seller = seller;
    this.locked = locked;
    this.createdAt = createdAt;
  }

  /**
   * Converts a user entity to the profile format.
   *
   * @param user the user
   * @return the profile
   */
  public static ProfileResponse from(AppUser user) {
    return new ProfileResponse(user.getId(), user.getPhone(), user.getFullName(),
        user.getDefaultAddress(), user.getRole(), user.isSeller(), user.isLocked(),
        user.getCreatedAt());
  }

  public Long getId() {
    return id;
  }

  public String getPhone() {
    return phone;
  }

  public String getFullName() {
    return fullName;
  }

  public String getDefaultAddress() {
    return defaultAddress;
  }

  public Role getRole() {
    return role;
  }

  public boolean isSeller() {
    return seller;
  }

  public boolean isLocked() {
    return locked;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
