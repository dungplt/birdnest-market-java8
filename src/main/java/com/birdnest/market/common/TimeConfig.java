package com.birdnest.market.common;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Provides the clock for all "now" values. Tests replace this bean. */
@Configuration
public class TimeConfig {

  /**
   * Returns the system clock in UTC.
   *
   * @return the clock
   */
  @Bean
  public Clock clock() {
    return Clock.systemUTC();
  }
}
