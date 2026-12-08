package ${package}.platform.contract;

/**
 * Deterministic application rejection that callers must not retry blindly without changing input or permissions.
 */
public class NonRetryableAppException extends AppException {

    public NonRetryableAppException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }

    public NonRetryableAppException(ErrorCode errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
    }

    public NonRetryableAppException(ErrorCode errorCode, String message, String operationCode, Throwable cause) {
        super(errorCode, message, operationCode, cause);
    }

    @Override
    public boolean isRetryable() {
        return false;
    }
}
