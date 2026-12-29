package com.example.Analitik.exception;

import com.example.Analitik.exception.ai.AiProviderException;

import com.example.Analitik.exception.dto.ResponseError;
import com.example.Analitik.service.ResourceNotFoundException;
import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // Власні винятки (CompanyNotFoundException, UserNotFoundException...)
    @ExceptionHandler(BaseException.class)
    public ResponseEntity<ResponseError> handleBaseException(
            BaseException exception,
            HttpServletRequest request) {

        return build(exception.getStatus(), exception.getMessage(), request);
    }

    // Помилки валідації DTO -> 400
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ResponseError> handleValidationException(
            MethodArgumentNotValidException exception,
            HttpServletRequest request) {

        log.warn("Request validation failed on {}", request.getRequestURI());
        return build(HttpStatus.BAD_REQUEST, "Перевірте правильність введених даних.", request);
    }

    // Некоректні дані -> 400
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ResponseError> handleIllegalArgument(
            IllegalArgumentException exception,
            HttpServletRequest request) {

        return build(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
    }

    // Не знайдено -> 404
    @ExceptionHandler({EntityNotFoundException.class, ResourceNotFoundException.class})
    public ResponseEntity<ResponseError> handleNotFound(
            RuntimeException exception,
            HttpServletRequest request) {

        return build(HttpStatus.NOT_FOUND, exception.getMessage(), request);
    }

    // Немає доступу -> 403 (в тому числі від @PreAuthorize)
    @ExceptionHandler({AccessDeniedException.class, SecurityException.class})
    public ResponseEntity<ResponseError> handleForbidden(
            RuntimeException exception,
            HttpServletRequest request) {

        return build(HttpStatus.FORBIDDEN, exception.getMessage(), request);
    }

    // Конфлікт стану (наприклад, email уже зайнятий) -> 409
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ResponseError> handleConflict(
            IllegalStateException exception,
            HttpServletRequest request) {

        return build(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    // AI provider errors -> 503 with a safe, actionable message.
    @ExceptionHandler(AiProviderException.class)
    public ResponseEntity<ResponseError> handleAiProviderException(
            AiProviderException exception,
            HttpServletRequest request) {
        log.error("AI provider unavailable on {}", request.getRequestURI(), exception);
        return build(HttpStatus.SERVICE_UNAVAILABLE,
                "AI-сервіс тимчасово недоступний. Спробуйте пізніше.", request);
    }


    @ExceptionHandler(org.springframework.data.redis.RedisConnectionFailureException.class)
    public ResponseEntity<ResponseError> handleRedisUnavailable(
            org.springframework.data.redis.RedisConnectionFailureException exception,
            HttpServletRequest request) {
        log.error("Redis is unavailable on {}", request.getRequestURI(), exception);
        return build(HttpStatus.SERVICE_UNAVAILABLE,
                "Сервіс тимчасово недоступний. Спробуйте пізніше.", request);
    }

    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public ResponseEntity<ResponseError> handleMissingStaticResource(
            org.springframework.web.servlet.resource.NoResourceFoundException exception,
            HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "Ресурс не знайдено.", request);
    }

    // Все інше -> 500, але з логуванням, щоб помилка не зникала
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ResponseError> handleGeneralException(
            Exception exception,
            HttpServletRequest request) {

        log.error("Unexpected error on {}", request.getRequestURI(), exception);

        return build(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Помилка на сервері. Спробуйте пізніше.",
                request
        );
    }

    private ResponseEntity<ResponseError> build(
            HttpStatus status,
            String message,
            HttpServletRequest request) {

        ResponseError response = new ResponseError(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI()
        );

        return ResponseEntity.status(status).body(response);
    }
}