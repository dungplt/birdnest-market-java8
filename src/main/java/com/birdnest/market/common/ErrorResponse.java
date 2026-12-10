package com.birdnest.market.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/** Body of every error response. The details are omitted when they are null. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {

  private final String code;
  private final String message;
  private final List<FieldDetail> details;

  /**
   * Creates the body.
   *
   * @param code the code text, for example COM-001
   * @param message the message
   * @param details the invalid fields, or null
   */
  public ErrorResponse(String code, String message, List<FieldDetail> details) {
    this.code = code;
    this.message = message;
    this.details = details;
  }

  /**
   * Returns the code text.
   *
   * @return the code text
   */
  public String getCode() {
    return code;
  }

  /**
   * Returns the message.
   *
   * @return the message
   */
  public String getMessage() {
    return message;
  }

  /**
   * Returns the invalid fields.
   *
   * @return the details, or null
   */
  public List<FieldDetail> getDetails() {
    return details;
  }

  /** One invalid field of a validation error. */
  public static class FieldDetail {

    private final String field;
    private final String message;

    /**
     * Creates the detail.
     *
     * @param field the field name or property path
     * @param message the validation message
     */
    public FieldDetail(String field, String message) {
      this.field = field;
      this.message = message;
    }

    /**
     * Returns the field name.
     *
     * @return the field name
     */
    public String getField() {
      return field;
    }

    /**
     * Returns the validation message.
     *
     * @return the validation message
     */
    public String getMessage() {
      return message;
    }
  }
}
