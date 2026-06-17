package de.fbeta.oncology.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {
  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
  @ExceptionHandler(ApiException.class)
  ResponseEntity<Map<String, Object>> handleApi(ApiException ex) {
    log.info("Handled API exception status={} code={} message={}", ex.getStatus(), ex.getCode(), ex.getMessage());
    log.debug("API exception details", ex);
    return ResponseEntity.status(ex.getStatus()).body(Map.of(
        "timestamp", Instant.now().toString(),
        "code", ex.getCode(),
        "message", ex.getMessage()
    ));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
    log.info("Handled request validation exception with {} field errors", ex.getBindingResult().getFieldErrorCount());
    log.debug("Request validation exception details", ex);
    return ResponseEntity.badRequest().body(Map.of(
        "timestamp", Instant.now().toString(),
        "code", "VALIDATION_ERROR",
        "message", "Request validation failed"
    ));
  }
}
