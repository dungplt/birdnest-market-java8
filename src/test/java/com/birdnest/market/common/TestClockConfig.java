package com.birdnest.market.common;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Test beans: a clock that tests can move, and a reset code sender that keeps the codes. */
@TestConfiguration
public class TestClockConfig {

  /**
   * Returns the clock of the tests. It is primary, so it replaces the app clock.
   *
   * @return the mutable clock
   */
  @Bean
  @Primary
  public MutableClock mutableClock() {
    return new MutableClock();
  }

  /**
   * Returns the reset code sender of the tests. It is primary, so it replaces the logging sender.
   *
   * @return the capturing sender
   */
  @Bean
  @Primary
  public CapturingResetCodeSender capturingResetCodeSender() {
    return new CapturingResetCodeSender();
  }
}
