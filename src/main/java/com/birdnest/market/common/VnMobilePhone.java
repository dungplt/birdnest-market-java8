package com.birdnest.market.common;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import javax.validation.Constraint;
import javax.validation.Payload;

/**
 * Checks that a string is a Vietnamese mobile number. A null value is valid, so pair it with
 * a not-blank check.
 */
@Documented
@Constraint(validatedBy = VnMobilePhoneValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface VnMobilePhone {

  /**
   * Returns the message of a failed check.
   *
   * @return the message
   */
  String message() default "Phone is not a Vietnamese mobile number.";

  /**
   * Returns the validation groups.
   *
   * @return the groups
   */
  Class<?>[] groups() default {};

  /**
   * Returns the payload.
   *
   * @return the payload
   */
  Class<? extends Payload>[] payload() default {};
}
