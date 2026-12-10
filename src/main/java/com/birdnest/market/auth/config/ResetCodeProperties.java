package com.birdnest.market.auth.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Settings of the reset code. The values come from {@code app.reset-code.*}. */
@Component
@ConfigurationProperties(prefix = "app.reset-code")
public class ResetCodeProperties {

  private Duration ttl;
  private int maxAttempts;

  public Duration getTtl() {
    return ttl;
  }

  public void setTtl(Duration ttl) {
    this.ttl = ttl;
  }

  public int getMaxAttempts() {
    return maxAttempts;
  }

  public void setMaxAttempts(int maxAttempts) {
    this.maxAttempts = maxAttempts;
  }
}
