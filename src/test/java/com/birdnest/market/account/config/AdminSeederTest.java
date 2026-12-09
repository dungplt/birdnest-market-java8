package com.birdnest.market.account.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.Role;
import com.birdnest.market.account.repository.AppUserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Unit tests of the seed ADMIN rules, with mocks and no Spring context. */
class AdminSeederTest {

  private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");
  private static final String SEED_PHONE = "0912345678";
  private static final String PLUS84_PHONE = "+84912345678";
  private static final String SEED_PASSWORD = "Admin#12345";
  private static final String HASH = "seed-hash";

  private final AppUserRepository users = mock(AppUserRepository.class);
  private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
  private final AdminProperties properties = new AdminProperties();
  private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
  private final AdminSeeder seeder = new AdminSeeder(users, passwordEncoder, properties, clock);

  @Test
  void createsAdminWhenNoneExists() {
    when(users.existsByRole(Role.ADMIN)).thenReturn(false);
    when(passwordEncoder.encode(SEED_PASSWORD)).thenReturn(HASH);
    properties.setSeedPhone(SEED_PHONE);
    properties.setSeedPassword(SEED_PASSWORD);

    seeder.run(null);

    ArgumentCaptor<AppUser> saved = ArgumentCaptor.forClass(AppUser.class);
    verify(users).save(saved.capture());
    AppUser admin = saved.getValue();
    assertEquals(PLUS84_PHONE, admin.getPhone());
    assertEquals(Role.ADMIN, admin.getRole());
    assertEquals(HASH, admin.getPasswordHash());
  }

  @Test
  void skipsWhenAdminExists() {
    when(users.existsByRole(Role.ADMIN)).thenReturn(true);
    properties.setSeedPhone(SEED_PHONE);
    properties.setSeedPassword(SEED_PASSWORD);

    seeder.run(null);

    verify(users, never()).save(any(AppUser.class));
  }

  @Test
  void skipsWhenNotConfigured() {
    when(users.existsByRole(Role.ADMIN)).thenReturn(false);

    seeder.run(null);

    verify(users, never()).save(any(AppUser.class));
  }
}
