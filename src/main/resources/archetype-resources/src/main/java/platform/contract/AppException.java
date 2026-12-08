package ${package}.platform.contract;

import java.util.Objects;

/**
 * Expected application-layer failure that may be retried according to caller policy.
 */
public class AppException extends RuntimeException {

    private final ErrorCode errorCode;
    private final String operationCode;

    public AppException(ErrorCode errorCode, String message) {
        this(errorCode, message, ErrorCode.DEFAULT_OPERATION, null);
    }

    public AppException(ErrorCode errorCode, String message, Throwable cause) {
        this(errorCode, message, ErrorCode.DEFAULT_OPERATION, cause);
    }

    public AppException(ErrorCode errorCode, String message, String operationCode, Throwable cause) {
        super(resolveMessage(errorCode, message), cause);
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode must not be null");
        this.operationCode = (operationCode == null || operationCode.isBlank())
                ? ErrorCode.DEFAULT_OPERATION : operationCode;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    public String operationCode() {
        return operationCode;
    }

    public boolean isRetryable() {
        return true;
    }

    private static String resolveMessage(ErrorCode errorCode, String message) {
        Objects.requireNonNull(errorCode, "errorCode must not be null");
        return (message == null || message.isBlank()) ? errorCode.defaultMessage() : message;
    }
}
