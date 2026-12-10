package com.birdnest.market.auth.service;

/** Port that delivers a reset code to a phone. A real SMS provider implements it later. */
public interface ResetCodeSender {

  /**
   * Sends a reset code.
   *
   * @param phone the phone in the {@code +84} form
   * @param code the six-digit code
   */
  void send(String phone, String code);
}
