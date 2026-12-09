package com.birdnest.market.auth.config;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Settings of the JWT tokens. The values come from {@code app.jwt.*}. */
@Component
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

  /** Minimum length of the secret in bytes. */
  static final int MIN_SECRET_BYTES = 32;

  private static final String HMAC_ALGORITHM = "HmacSHA256";

  private String secret;
  private Duration accessTtl;
  private Duration refreshTtl;

  public String getSecret() {
    return secret;
  }

  public void setSecret(String secret) {
    this.secret = secret;
  }

  public Duration getAccessTtl() {
    return accessTtl;
  }

  public void setAccessTtl(Duration accessTtl) {
    this.accessTtl = accessTtl;
  }

  public Duration getRefreshTtl() {
    return refreshTtl;
  }

  public void setRefreshTtl(Duration refreshTtl) {
    this.refreshTtl = refreshTtl;
  }

  /**
   * Returns the HMAC key that signs the tokens.
   *
   * @return the key
   * @throws IllegalStateException when the secret is missing or shorter than 32 bytes
   */
  public SecretKey signingKey() {
    byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
    if (bytes.length < MIN_SECRET_BYTES) {
      throw new IllegalStateException("app.jwt.secret must be at least 32 bytes.");
    }
    return new SecretKeySpec(bytes, HMAC_ALGORITHM);
  }
}
