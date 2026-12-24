package com.birdnest.market.account.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.birdnest.market.account.dto.ChangePasswordRequest;
import com.birdnest.market.account.dto.RegisterRequest;
import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.Role;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.account.service.AccountService;
import com.birdnest.market.auth.service.RefreshTokenService;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.order.service.SellerRevocation;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Unit tests of the account rules, with mocks and no Spring context. */
class AccountServiceImplTest {

  private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");
  private static final Long USER_ID = 7L;
  private static final Long ADMIN_ID = 8L;
  private static final String LOCAL_PHONE = "0912345678";
  private static final String PLUS84_PHONE = "+84912345678";
  private static final String PASSWORD = "Password#123";
  private static final String NEW_PASSWORD = "NewPassword#456";
  private static final String HASH = "old-hash";
  private static final String NEW_HASH = "new-hash";
  private static final String FULL_NAME = "Test Person";
  private static final String ADDRESS = "2 Test Avenue";

  private final AppUserRepository users = mock(AppUserRepository.class);
  private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
  private final RefreshTokenService refreshTokens = mock(RefreshTokenService.class);
  private final SellerRevocation sellerRevocation = mock(SellerRevocation.class);
  private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
  private final AccountService service =
      new AccountServiceImpl(users, passwordEncoder, refreshTokens, sellerRevocation, clock);

  @Test
  void registerNormalizesPhone() {
    when(users.findByPhone(PLUS84_PHONE)).thenReturn(Optional.empty());
    when(users.save(any(AppUser.class))).thenAnswer(invocation -> invocation.getArgument(0));
    when(passwordEncoder.encode(PASSWORD)).thenReturn(HASH);
    RegisterRequest request = new RegisterRequest();
    request.setPhone(LOCAL_PHONE);
    request.setPassword(PASSWORD);
    request.setFullName(FULL_NAME);
    request.setDefaultAddress(ADDRESS);

    service.register(request);

    verify(users).findByPhone(PLUS84_PHONE);
    ArgumentCaptor<AppUser> saved = ArgumentCaptor.forClass(AppUser.class);
    verify(users).save(saved.capture());
    assertEquals(PLUS84_PHONE, saved.getValue().getPhone());
  }

  @Test
  void changePasswordRevokesTokens() {
    AppUser user = new AppUser();
    user.setPasswordHash(HASH);
    when(users.findById(USER_ID)).thenReturn(Optional.of(user));
    when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);
    when(passwordEncoder.encode(NEW_PASSWORD)).thenReturn(NEW_HASH);
    ChangePasswordRequest request = new ChangePasswordRequest();
    request.setOldPassword(PASSWORD);
    request.setNewPassword(NEW_PASSWORD);

    service.changePassword(USER_ID, request);

    assertEquals(NEW_HASH, user.getPasswordHash());
    verify(refreshTokens).revokeAll(USER_ID);
  }

  @Test
  void adminCannotChangeOwnRole() {
    BusinessException error = assertThrows(BusinessException.class,
        () -> service.changeRole(ADMIN_ID, ADMIN_ID, Role.USER.name()));
    assertEquals(ErrorCode.SELF_CHANGE_NOT_ALLOWED, error.getErrorCode());
  }
}
