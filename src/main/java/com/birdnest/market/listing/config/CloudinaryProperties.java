package com.birdnest.market.listing.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Cloudinary settings. The values come from {@code app.cloudinary.*}. The API secret must never
 * reach a log, an error, or a response, so this class has no {@code toString}.
 */
@Component
@ConfigurationProperties(prefix = "app.cloudinary")
public class CloudinaryProperties {

  private String cloudName;
  private String apiKey;
  private String apiSecret;

  public String getCloudName() {
    return cloudName;
  }

  public void setCloudName(String cloudName) {
    this.cloudName = cloudName;
  }

  public String getApiKey() {
    return apiKey;
  }

  public void setApiKey(String apiKey) {
    this.apiKey = apiKey;
  }

  public String getApiSecret() {
    return apiSecret;
  }

  public void setApiSecret(String apiSecret) {
    this.apiSecret = apiSecret;
  }

  /**
   * Tells if photo upload can work.
   *
   * @return true when the cloud name, the key, and the secret are set
   */
  public boolean isConfigured() {
    return StringUtils.hasText(cloudName) && StringUtils.hasText(apiKey)
        && StringUtils.hasText(apiSecret);
  }
}
