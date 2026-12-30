package com.smartinventory.common.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final ApiErrorWriter errors;

    public GlobalExceptionHandler(ApiErrorWriter errors) {
        this.errors = errors;
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiErrorResponse> handleApiException(ApiException exception, HttpServletRequest request) {
        ApiErrorResponse body = errors.body(exception.getStatus(), exception.getMessage(), request.getRequestURI());
        log.warn("request rejected referenceId={} status={}", body.referenceId(), body.status());
        return ResponseEntity.status(exception.getStatus()).body(body);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedException exception, HttpServletRequest request) {
        ApiErrorResponse body = errors.body(
                HttpStatus.FORBIDDEN,
                "You do not have access to this resource",
                request.getRequestURI()
        );
        log.warn("request rejected referenceId={} status={}", body.referenceId(), body.status());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
    }

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class
    })
    ResponseEntity<ApiErrorResponse> handleInvalidRequest(Exception exception, HttpServletRequest request) {
        ApiErrorResponse body = errors.body(HttpStatus.BAD_REQUEST, "The request is invalid", request.getRequestURI());
        log.warn("invalid request referenceId={}", body.referenceId());
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiErrorResponse> handleNoResource(NoResourceFoundException exception, HttpServletRequest request) {
        ApiErrorResponse body = errors.body(HttpStatus.NOT_FOUND, "The requested resource was not found", request.getRequestURI());
        log.warn("resource not found referenceId={}", body.referenceId());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorResponse> handleConflict(DataIntegrityViolationException exception, HttpServletRequest request) {
        ApiErrorResponse body = errors.body(
                HttpStatus.CONFLICT,
                "The request conflicts with existing data",
                request.getRequestURI()
        );
        log.warn("data conflict referenceId={}", body.referenceId(), exception);
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiErrorResponse> handleUnexpected(Exception exception, HttpServletRequest request) {
        ApiErrorResponse body = errors.body(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected error occurred",
                request.getRequestURI()
        );
        log.error("request failed referenceId={}", body.referenceId(), exception);
        return ResponseEntity.internalServerError().body(body);
    }
}
