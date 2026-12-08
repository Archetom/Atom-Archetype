package ${package}.features.user.app;

import ${package}.platform.contract.OperationCode;

/**
 * Stable operation identifiers for User use cases.
 */
public enum UserOperation implements OperationCode {

    USER_CREATE("1001", "Create user"),
    USER_GET("1002", "Get user by ID"),
    USER_QUERY("1003", "Query users"),
    USER_UPDATE_STATUS("1004", "Update user status"),
    USER_DELETE("1005", "Soft-delete user");

    private final String code;
    private final String description;

    UserOperation(String code, String description) {
        this.code = code;
        this.description = description;
    }

    @Override
    public String code() {
        return code;
    }

    @Override
    public String description() {
        return description;
    }
}
