package de.fbeta.oncology.exception;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {
  private final HttpStatus status;
  private final String code;

  public ApiException(HttpStatus status, String code, String message) {
    super(message);
    this.status = status;
    this.code = code;
  }

  public HttpStatus getStatus() { return status; }
  public String getCode() { return code; }

  public static ApiException validation(String message) { return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message); }
  public static ApiException notFound(String message) { return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", message); }
  public static ApiException alreadySubmitted(String message) { return new ApiException(HttpStatus.CONFLICT, "ALREADY_SUBMITTED", message); }
  public static ApiException tokenExpired(String message) { return new ApiException(HttpStatus.GONE, "TOKEN_EXPIRED", message); }
  public static ApiException upstream(String message) { return new ApiException(HttpStatus.BAD_GATEWAY, "UPSTREAM_ERROR", message); }
  public static ApiException forbidden(String message) { return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", message); }
  public static ApiException disabled(String message) { return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "FEATURE_DISABLED", message); }
}
