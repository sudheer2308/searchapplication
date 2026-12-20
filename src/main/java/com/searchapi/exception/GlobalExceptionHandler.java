package com.searchapi.exception;

import com.searchapi.service.InvalidSearchException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    public record ApiError(int status, String message) {
    }

    @ExceptionHandler(InvalidSearchException.class)
    ResponseEntity<ApiError> invalid(InvalidSearchException e) {
        return respond(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    /** e.g. size=abc or page=1.5 */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiError> typeMismatch(MethodArgumentTypeMismatchException e) {
        return respond(HttpStatus.BAD_REQUEST, e.getName() + " must be a valid integer");
    }

    /** MongoDB down or failing: a clear 503 the UI can show instead of a stack trace. */
    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<ApiError> database(DataAccessException e) {
        log.warn("Database unavailable", e);
        return respond(HttpStatus.SERVICE_UNAVAILABLE, "Search is temporarily unavailable");
    }

    private static ResponseEntity<ApiError> respond(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ApiError(status.value(), message));
    }
}
