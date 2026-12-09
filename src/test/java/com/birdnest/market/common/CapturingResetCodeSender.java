package com.birdnest.market.common;

import com.birdnest.market.auth.service.ResetCodeSender;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Test sender that keeps the last reset code of each phone, so a test can read it. */
public class CapturingResetCodeSender implements ResetCodeSender {

  private final Map<String, String> codes = new ConcurrentHashMap<>();

  @Override
  public void send(String phone, String code) {
    codes.put(phone, code);
  }

  /**
   * Returns the last code sent to a phone.
   *
   * @param phone the phone in the {@code +84} form
   * @return the last code, or null when none was sent
   */
  public String lastCode(String phone) {
    return codes.get(phone);
  }
}
