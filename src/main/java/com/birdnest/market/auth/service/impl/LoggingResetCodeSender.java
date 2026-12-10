package com.birdnest.market.auth.service.impl;

import com.birdnest.market.auth.service.ResetCodeSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Sender for every profile except prod. It writes the code to the log and sends nothing. */
@Component
@Profile("!prod")
public class LoggingResetCodeSender implements ResetCodeSender {

  private static final Logger LOG = LoggerFactory.getLogger(LoggingResetCodeSender.class);

  @Override
  public void send(String phone, String code) {
    LOG.info("Reset code for {} is {}", phone, code);
  }
}
