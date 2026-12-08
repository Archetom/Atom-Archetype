package ${package}.features.user.app;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Paginated filter contract for querying visible users in the caller's tenant.
 */
public record UserQuery(
        String username,
        String email,
        String status,
        @Min(value = 1, message = "Page number must be at least 1")
        Integer page,
        @Min(value = 1, message = "Page size must be at least 1")
        @Max(value = 100, message = "Page size must not exceed 100")
        Integer size
) {

    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    public UserQuery {
        page = page == null ? DEFAULT_PAGE : page;
        size = size == null ? DEFAULT_SIZE : size;
    }
}
