package com.birdnest.market.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.Collections;
import javax.validation.ConstraintViolation;
import javax.validation.ConstraintViolationException;
import javax.validation.Path;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Unit tests of {@link GlobalExceptionHandler}: each handler gives the right code and status. */
class GlobalExceptionHandlerTest {

  private static final String FIELD = "phone";
  private static final String FIELD_MESSAGE = "must not be blank";
  private static final String SELLER_CONSTRAINT = "uq_seller_request_pending";
  private static final String PHONE_CONSTRAINT = "app_user_phone_key";
  private static final String OTHER_CONSTRAINT = "some_other_constraint";
  private static final String SECRET_TEXT = "secret stack detail";

  private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

  @Test
  void businessExceptionGivesItsOwnCode() {
    ResponseEntity<ErrorResponse> response =
        handler.handleBusiness(new BusinessException(ErrorCode.USER_NOT_FOUND));

    assertCode(response, ErrorCode.USER_NOT_FOUND);
    assertNull(response.getBody().getDetails());
  }

  @Test
  void bodyValidationListsEachInvalidField() throws NoSuchMethodException {
    BeanPropertyBindingResult fieldResult = new BeanPropertyBindingResult(new Sample(), "sample");
    fieldResult.addError(
        new FieldError("sample", FIELD, FIELD_MESSAGE));
    Method method = Sample.class.getDeclaredMethod("accept", String.class);
    MethodArgumentNotValidException exception =
        new MethodArgumentNotValidException(new MethodParameter(method, 0), fieldResult);

    ResponseEntity<ErrorResponse> response = handler.handleBodyValidation(exception);

    assertCode(response, ErrorCode.VALIDATION_FAILED);
    assertEquals(1, response.getBody().getDetails().size());
    assertEquals(FIELD, response.getBody().getDetails().get(0).getField());
    assertEquals(FIELD_MESSAGE, response.getBody().getDetails().get(0).getMessage());
  }

  @Test
  void constraintViolationListsEachInvalidParameter() {
    Path path = mock(Path.class);
    when(path.toString()).thenReturn(FIELD);
    ConstraintViolation<?> violation = mock(ConstraintViolation.class);
    when(violation.getPropertyPath()).thenReturn(path);
    when(violation.getMessage()).thenReturn(FIELD_MESSAGE);
    ConstraintViolationException exception =
        new ConstraintViolationException(Collections.singleton(violation));

    ResponseEntity<ErrorResponse> response = handler.handleConstraint(exception);

    assertCode(response, ErrorCode.VALIDATION_FAILED);
    assertEquals(FIELD, response.getBody().getDetails().get(0).getField());
    assertEquals(FIELD_MESSAGE, response.getBody().getDetails().get(0).getMessage());
  }

  @Test
  void unreadableBodyGivesMalformedRequest() {
    HttpMessageNotReadableException exception =
        new HttpMessageNotReadableException(SECRET_TEXT, mock(HttpInputMessage.class));

    ResponseEntity<ErrorResponse> response = handler.handleNotReadable(exception);

    assertCode(response, ErrorCode.MALFORMED_REQUEST);
    assertFalse(response.getBody().getMessage().contains(SECRET_TEXT));
  }

  @Test
  void parameterOfWrongTypeGivesValidationFailed() throws NoSuchMethodException {
    Method method = Sample.class.getDeclaredMethod("accept", String.class);
    MethodArgumentTypeMismatchException exception = new MethodArgumentTypeMismatchException(
        "abc", Integer.class, "page", new MethodParameter(method, 0), new RuntimeException());

    ResponseEntity<ErrorResponse> response = handler.handleTypeMismatch(exception);

    assertCode(response, ErrorCode.VALIDATION_FAILED);
  }

  @Test
  void accessDeniedGivesForbidden() {
    ResponseEntity<ErrorResponse> response =
        handler.handleAccessDenied(new AccessDeniedException(SECRET_TEXT));

    assertCode(response, ErrorCode.FORBIDDEN);
  }

  @Test
  void authenticationFailureGivesUnauthenticated() {
    ResponseEntity<ErrorResponse> response =
        handler.handleAuthentication(new BadCredentialsException(SECRET_TEXT));

    assertCode(response, ErrorCode.UNAUTHENTICATED);
  }

  @Test
  void pendingSellerRequestConstraintGivesSellerRequestPending() {
    ResponseEntity<ErrorResponse> response =
        handler.handleDataIntegrity(integrity(SELLER_CONSTRAINT));

    assertCode(response, ErrorCode.SELLER_REQUEST_PENDING);
  }

  @Test
  void phoneConstraintGivesPhoneTaken() {
    ResponseEntity<ErrorResponse> response =
        handler.handleDataIntegrity(integrity(PHONE_CONSTRAINT));

    assertCode(response, ErrorCode.PHONE_TAKEN);
  }

  @Test
  void unknownConstraintGivesInternalError() {
    ResponseEntity<ErrorResponse> response =
        handler.handleDataIntegrity(integrity(OTHER_CONSTRAINT));

    assertCode(response, ErrorCode.INTERNAL_ERROR);
    assertFalse(response.getBody().getMessage().contains(OTHER_CONSTRAINT));
  }

  @Test
  void unexpectedExceptionGivesInternalErrorWithoutDetail() {
    ResponseEntity<ErrorResponse> response =
        handler.handleUnexpected(new IllegalStateException(SECRET_TEXT));

    assertCode(response, ErrorCode.INTERNAL_ERROR);
    assertFalse(response.getBody().getMessage().contains(SECRET_TEXT));
    assertNull(response.getBody().getDetails());
  }

  private static DataIntegrityViolationException integrity(String constraint) {
    return new DataIntegrityViolationException(
        "could not execute statement",
        new IllegalStateException("violates constraint \"" + constraint + "\""));
  }

  private static void assertCode(ResponseEntity<ErrorResponse> response, ErrorCode expected) {
    assertEquals(expected.getStatus(), response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals(expected.getCode(), response.getBody().getCode());
    assertEquals(expected.getMessage(), response.getBody().getMessage());
  }

  /** Target of the method parameter that the exceptions need. */
  private static final class Sample {

    @SuppressWarnings("unused")
    void accept(String value) {
      // Never called. Only its signature is used.
    }
  }
}
