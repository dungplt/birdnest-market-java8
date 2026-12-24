package com.birdnest.market.common;

import java.util.ArrayList;
import java.util.List;
import javax.validation.ConstraintViolation;
import javax.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Turns every exception into the error body with an error code. */
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);
  private static final String UQ_SELLER_REQUEST_PENDING = "uq_seller_request_pending";
  private static final String PHONE_KEY = "app_user_phone_key";
  private static final String PHONE_WORD = "phone";

  /**
   * Handles a business rule failure.
   *
   * @param ex the exception
   * @return the error body with the code of the exception
   */
  @ExceptionHandler(BusinessException.class)
  public ResponseEntity<ErrorResponse> handleBusiness(BusinessException ex) {
    ErrorCode code = ex.getErrorCode();
    return ResponseEntity.status(code.getStatus())
        .body(new ErrorResponse(code.getCode(), ex.getMessage(), null));
  }

  /**
   * Handles a failed bean validation of a request body.
   *
   * @param ex the exception
   * @return the error body with the invalid fields
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorResponse> handleBodyValidation(MethodArgumentNotValidException ex) {
    List<ErrorResponse.FieldDetail> details = new ArrayList<>();
    for (FieldError error : ex.getBindingResult().getFieldErrors()) {
      details.add(new ErrorResponse.FieldDetail(error.getField(), error.getDefaultMessage()));
    }
    return respond(ErrorCode.VALIDATION_FAILED, details);
  }

  /**
   * Handles a failed constraint on a parameter.
   *
   * @param ex the exception
   * @return the error body with the invalid fields
   */
  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ErrorResponse> handleConstraint(ConstraintViolationException ex) {
    List<ErrorResponse.FieldDetail> details = new ArrayList<>();
    for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
      details.add(new ErrorResponse.FieldDetail(
          violation.getPropertyPath().toString(), violation.getMessage()));
    }
    return respond(ErrorCode.VALIDATION_FAILED, details);
  }

  /**
   * Handles a request body that cannot be read.
   *
   * @param ex the exception
   * @return the error body with code COM-002
   */
  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ErrorResponse> handleNotReadable(HttpMessageNotReadableException ex) {
    return respond(ErrorCode.MALFORMED_REQUEST, null);
  }

  /**
   * Handles a parameter with a wrong type, for example a page that is not a number.
   *
   * @param ex the exception
   * @return the error body with code COM-001
   */
  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ErrorResponse> handleTypeMismatch(
      MethodArgumentTypeMismatchException ex) {
    return respond(ErrorCode.VALIDATION_FAILED, null);
  }

  /**
   * Handles a denied access.
   *
   * @param ex the exception
   * @return the error body with code AUTH-002
   */
  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
    return respond(ErrorCode.FORBIDDEN, null);
  }

  /**
   * Handles a missing or invalid login.
   *
   * @param ex the exception
   * @return the error body with code AUTH-001
   */
  @ExceptionHandler(AuthenticationException.class)
  public ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException ex) {
    return respond(ErrorCode.UNAUTHENTICATED, null);
  }

  /**
   * Handles a database constraint violation. The constraint name picks the code.
   *
   * @param ex the exception
   * @return the error body with SEL-001, ACC-001, or COM-003
   */
  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ErrorResponse> handleDataIntegrity(
      DataIntegrityViolationException ex) {
    String text = ex.getMessage() + " " + ex.getMostSpecificCause().getMessage();
    if (text.contains(UQ_SELLER_REQUEST_PENDING)) {
      return respond(ErrorCode.SELLER_REQUEST_PENDING, null);
    }
    if (text.contains(PHONE_KEY) || text.contains(PHONE_WORD)) {
      return respond(ErrorCode.PHONE_TAKEN, null);
    }
    return handleUnexpected(ex);
  }

  /**
   * Handles any other exception. The stack goes to the log, not to the body.
   *
   * @param ex the exception
   * @return the error body with code COM-003
   */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
    LOG.error("Unexpected error", ex);
    return respond(ErrorCode.INTERNAL_ERROR, null);
  }

  private ResponseEntity<ErrorResponse> respond(
      ErrorCode code, List<ErrorResponse.FieldDetail> details) {
    HttpStatus status = code.getStatus();
    return ResponseEntity.status(status)
        .body(new ErrorResponse(code.getCode(), code.getMessage(), details));
  }
}
