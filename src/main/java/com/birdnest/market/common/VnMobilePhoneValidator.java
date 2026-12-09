package com.birdnest.market.common;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

/** Validator of {@link VnMobilePhone}. It uses the same pattern as {@link PhoneNumbers}. */
public class VnMobilePhoneValidator implements ConstraintValidator<VnMobilePhone, String> {

  @Override
  public boolean isValid(String value, ConstraintValidatorContext context) {
    return value == null || PhoneNumbers.isValid(value);
  }
}
