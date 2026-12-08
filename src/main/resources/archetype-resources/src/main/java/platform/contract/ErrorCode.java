package ${package}.platform.contract;

import ${package}.platform.domain.DomainError;

/**
 * Stable application error classifications used to format public error codes and HTTP status mappings.
 */
public enum ErrorCode {

    UNKNOWN("000", "Unexpected internal error", "5", "S"),
    SYSTEM("001", "System error", "5", "S"),
    OPERATION_NOT_ALLOWED("002", "Operation is not allowed", "1", "B"),
    PARAMETER_INVALID("101", "Request parameters are invalid", "1", "B"),
    AUTHENTICATION_REQUIRED("102", "Authentication is required", "1", "B"),
    ACCESS_DENIED("103", "Access is denied", "1", "B"),
    VERSION_CONFLICT("200", "Resource version conflict", "1", "B"),
    CONCURRENT_OPERATION("201", "Concurrent operation timed out", "1", "B"),
    RESOURCE_NOT_FOUND("300", "Requested resource was not found", "1", "B"),
    RESOURCE_ALREADY_EXISTS("302", "Resource already exists", "1", "B"),
    DOMAIN_RULE_VIOLATION("303", "Domain rule violation", "1", "B");

    public static final String DEFAULT_OPERATION = "9999";
    private static final String PREFIX = "DE0";

    private final String code;
    private final String defaultMessage;
    private final String level;
    private final String type;

    ErrorCode(String code, String defaultMessage, String level, String type) {
        this.code = code;
        this.defaultMessage = defaultMessage;
        this.level = level;
        this.type = type;
    }

    public String code() {
        return code;
    }

    public String defaultMessage() {
        return defaultMessage;
    }

    public boolean isInternalError() {
        return this == UNKNOWN || this == SYSTEM;
    }

    /**
     * Builds the complete public error code for an operation (e.g. {@code DE01B1001101}).
     */
    public String formatCode(String operationCode) {
        String op = (operationCode == null || operationCode.isBlank()) ? DEFAULT_OPERATION : operationCode;
        return PREFIX + level + type + op + code;
    }

    public static ErrorCode fromDomainError(DomainError domainError) {
        if (domainError == null) {
            return UNKNOWN;
        }
        return switch (domainError) {
            case INVALID_VALUE -> PARAMETER_INVALID;
            case RULE_VIOLATION -> DOMAIN_RULE_VIOLATION;
            case NOT_FOUND -> RESOURCE_NOT_FOUND;
            case ALREADY_EXISTS -> RESOURCE_ALREADY_EXISTS;
            case VERSION_CONFLICT -> VERSION_CONFLICT;
        };
    }
}
