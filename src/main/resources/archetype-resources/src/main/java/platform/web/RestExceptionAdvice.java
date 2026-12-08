package ${package}.platform.web;

import ${package}.platform.contract.ApiError;
import ${package}.platform.contract.AppException;
import ${package}.platform.contract.ErrorCode;
import ${package}.platform.domain.DomainException;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageConversionException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.stream.Collectors;

/**
 * Translates transport, application, and domain exceptions into stable {@link ApiError} HTTP responses.
 *
 * <p>Never echoes rejected input values, raw request payloads, or internal exception messages.</p>
 */
@RestControllerAdvice
public class RestExceptionAdvice {

    private static final Logger log = LoggerFactory.getLogger(RestExceptionAdvice.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException exception) {
        String details = exception.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .filter(msg -> msg != null && !msg.isBlank())
                .distinct()
                .collect(Collectors.joining("; "));
        String message = details.isEmpty() ? ErrorCode.PARAMETER_INVALID.defaultMessage() : details;
        return buildResponse(ErrorCode.PARAMETER_INVALID, ErrorCode.DEFAULT_OPERATION, message);
    }

    @ExceptionHandler(HttpMessageConversionException.class)
    public ResponseEntity<ApiError> handleMessageConversion(HttpMessageConversionException exception) {
        log.warn("Request body conversion failed: exceptionType={}", exception.getClass().getName());
        return buildResponse(
                ErrorCode.PARAMETER_INVALID,
                ErrorCode.DEFAULT_OPERATION,
                ErrorCode.PARAMETER_INVALID.defaultMessage());
    }

    @ExceptionHandler({
            ConstraintViolationException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class
    })
    public ResponseEntity<ApiError> handleRequestParameter(Exception exception) {
        log.warn("Request parameter validation failed: {}", exception.getClass().getSimpleName());
        return buildResponse(
                ErrorCode.PARAMETER_INVALID,
                ErrorCode.DEFAULT_OPERATION,
                ErrorCode.PARAMETER_INVALID.defaultMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException exception) {
        log.warn("Request access denied: exceptionType={}", exception.getClass().getName());
        return buildResponse(
                ErrorCode.ACCESS_DENIED,
                ErrorCode.DEFAULT_OPERATION,
                ErrorCode.ACCESS_DENIED.defaultMessage());
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ApiError> handleDomainException(DomainException exception) {
        ErrorCode errorCode = ErrorCode.fromDomainError(exception.error());
        log.warn("Domain request rejected: error={}", exception.error());
        return buildResponse(errorCode, ErrorCode.DEFAULT_OPERATION, exception.getMessage());
    }

    @ExceptionHandler(AppException.class)
    public ResponseEntity<ApiError> handleAppException(AppException exception) {
        ErrorCode errorCode = exception.errorCode();
        if (errorCode.isInternalError()) {
            log.error("Internal application failure: code={}", errorCode, exception);
            return buildResponse(errorCode, exception.operationCode(), errorCode.defaultMessage());
        }
        log.warn("Application request rejected: code={}, operation={}", errorCode, exception.operationCode());
        return buildResponse(errorCode, exception.operationCode(), exception.getMessage());
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<ApiError> handleLockTimeout(PessimisticLockingFailureException exception) {
        log.warn("Concurrent lock acquisition timed out");
        return buildResponse(
                ErrorCode.CONCURRENT_OPERATION,
                ErrorCode.DEFAULT_OPERATION,
                ErrorCode.CONCURRENT_OPERATION.defaultMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception exception) {
        if (exception instanceof ErrorResponse errorResponse && errorResponse.getStatusCode().is4xxClientError()) {
            return handleFrameworkClientError(exception, errorResponse.getStatusCode(), errorResponse.getHeaders());
        }
        log.error("Unexpected request failure", exception);
        return buildResponse(
                ErrorCode.UNKNOWN,
                ErrorCode.DEFAULT_OPERATION,
                ErrorCode.UNKNOWN.defaultMessage());
    }

    private ResponseEntity<ApiError> handleFrameworkClientError(
            Exception exception,
            HttpStatusCode status,
            HttpHeaders headers
    ) {
        log.warn("Request rejected by Spring MVC: status={}, exceptionType={}",
                status.value(), exception.getClass().getName());
        ErrorCode errorCode = status.value() == HttpStatus.NOT_FOUND.value()
                ? ErrorCode.RESOURCE_NOT_FOUND
                : ErrorCode.PARAMETER_INVALID;
        HttpStatus knownStatus = HttpStatus.resolve(status.value());
        String safeMessage = knownStatus != null ? knownStatus.getReasonPhrase() : errorCode.defaultMessage();
        ApiError body = new ApiError(
                errorCode.formatCode(ErrorCode.DEFAULT_OPERATION),
                safeMessage,
                MDC.get(RequestIdFilter.MDC_KEY));
        return ResponseEntity.status(status).headers(headers).body(body);
    }

    private static ResponseEntity<ApiError> buildResponse(
            ErrorCode errorCode,
            String operationCode,
            String message
    ) {
        String safeMessage = (errorCode.isInternalError() || message == null || message.isBlank())
                ? errorCode.defaultMessage()
                : message;
        ApiError body = new ApiError(
                errorCode.formatCode(operationCode),
                safeMessage,
                MDC.get(RequestIdFilter.MDC_KEY));
        return ResponseEntity.status(resolveHttpStatus(errorCode)).body(body);
    }

    public static HttpStatus resolveHttpStatus(ErrorCode errorCode) {
        return switch (errorCode) {
            case PARAMETER_INVALID -> HttpStatus.BAD_REQUEST;
            case AUTHENTICATION_REQUIRED -> HttpStatus.UNAUTHORIZED;
            case ACCESS_DENIED -> HttpStatus.FORBIDDEN;
            case RESOURCE_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case VERSION_CONFLICT, CONCURRENT_OPERATION, RESOURCE_ALREADY_EXISTS -> HttpStatus.CONFLICT;
            case UNKNOWN, SYSTEM -> HttpStatus.INTERNAL_SERVER_ERROR;
            case OPERATION_NOT_ALLOWED, DOMAIN_RULE_VIOLATION -> HttpStatus.UNPROCESSABLE_CONTENT;
        };
    }
}
