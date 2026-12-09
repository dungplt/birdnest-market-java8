package com.birdnest.market.account.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Seed admin settings. The values come from {@code app.admin.*}. A blank value is not set. */
@Component
@ConfigurationProperties(prefix = "app.admin")
public class AdminProperties {

  private String seedPhone;
  private String seedPassword;

  public String getSeedPhone() {
    return seedPhone;
  }

  public void setSeedPhone(String seedPhone) {
    this.seedPhone = seedPhone;
  }

  public String getSeedPassword() {
    return seedPassword;
  }

  public void setSeedPassword(String seedPassword) {
    this.seedPassword = seedPassword;
  }
}
