package com.birdnest.market.common;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** Base class for tests that run the app against a PostgreSQL container. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestClockConfig.class)
public abstract class PostgresTestBase {

  private static final PostgreSQLContainer<?> POSTGRES =
      new PostgreSQLContainer<>(DockerImageName.parse("postgres:16-alpine"));
  private static final String TEST_JWT_SECRET = "test-secret-0123456789abcdefghijklmnopqr";
  private static final String TEST_BCRYPT_STRENGTH = "4";

  private static final String TEST_CLOUD_NAME = "demo-cloud";
  private static final String TEST_CLOUD_KEY = "fake-key-for-tests";
  private static final String TEST_CLOUD_SECRET = "fake-secret-for-tests";

  static {
    POSTGRES.start();
  }

  /**
   * Points the data source at the test container and sets the test security values.
   *
   * @param registry the property registry of the test context
   */
  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add("app.jwt.secret", () -> TEST_JWT_SECRET);
    registry.add("app.security.bcrypt-strength", () -> TEST_BCRYPT_STRENGTH);
    registry.add("app.order.expiry-enabled", () -> "false");
    // Made-up values, so a test never reads the real ones from the local settings file.
    registry.add("app.cloudinary.cloud-name", () -> TEST_CLOUD_NAME);
    registry.add("app.cloudinary.api-key", () -> TEST_CLOUD_KEY);
    registry.add("app.cloudinary.api-secret", () -> TEST_CLOUD_SECRET);
  }
}
