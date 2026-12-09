package com.birdnest.market.account.config;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.Role;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.PhoneNumbers;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first ADMIN at start, when no ADMIN exists and the seed settings are set. */
@Component
public class AdminSeeder implements ApplicationRunner {

  private static final Logger LOG = LoggerFactory.getLogger(AdminSeeder.class);
  private static final String FULL_NAME = "Administrator";
  private static final String ADDRESS = "N/A";

  private final AppUserRepository users;
  private final PasswordEncoder passwordEncoder;
  private final AdminProperties properties;
  private final Clock clock;

  /**
   * Creates the seeder.
   *
   * @param users data access for users
   * @param passwordEncoder hashes the seed password
   * @param properties the seed settings
   * @param clock the clock for all times
   */
  public AdminSeeder(AppUserRepository users, PasswordEncoder passwordEncoder,
      AdminProperties properties, Clock clock) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.properties = properties;
    this.clock = clock;
  }

  /**
   * Creates the seed ADMIN when none exists and both seed settings are set. Otherwise it logs
   * one line and does nothing.
   *
   * @param args the application arguments, not used
   */
  @Override
  public void run(ApplicationArguments args) {
    String phone = properties.getSeedPhone();
    String password = properties.getSeedPassword();
    if (users.existsByRole(Role.ADMIN) || isBlank(phone) || isBlank(password)) {
      LOG.info("Admin seed skipped: an ADMIN exists or the seed settings are not set.");
      return;
    }
    Instant now = Instant.now(clock);
    AppUser admin = new AppUser();
    admin.setPhone(PhoneNumbers.normalize(phone));
    admin.setPasswordHash(passwordEncoder.encode(password));
    admin.setFullName(FULL_NAME);
    admin.setDefaultAddress(ADDRESS);
    admin.setRole(Role.ADMIN);
    admin.setCreatedAt(now);
    admin.setUpdatedAt(now);
    users.save(admin);
    LOG.info("Seed admin created.");
  }

  private static boolean isBlank(String value) {
    return value == null || value.trim().isEmpty();
  }
}
