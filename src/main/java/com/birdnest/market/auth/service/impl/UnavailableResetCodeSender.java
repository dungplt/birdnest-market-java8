package com.birdnest.market.auth.service.impl;

import com.birdnest.market.auth.service.ResetCodeSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Sender for the prod profile until a real SMS provider exists. It logs a warning, never the
 * code.
 */
@Component
@Profile("prod")
public class UnavailableResetCodeSender implements ResetCodeSender {

  private static final Logger LOG = LoggerFactory.getLogger(UnavailableResetCodeSender.class);

  @Override
  public void send(String phone, String code) {
    LOG.warn("No reset code provider is configured. A reset code was not sent.");
  }
}
