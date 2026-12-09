package com.birdnest.market.account.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;

/** Body of a role change. The role is USER or ADMIN. */
public class RoleChangeRequest {

  @NotBlank
  @Pattern(regexp = "USER|ADMIN")
  private String role;

  public String getRole() {
    return role;
  }

  public void setRole(String role) {
    this.role = role;
  }
}
