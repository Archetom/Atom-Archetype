package ${package}.platform.contract;

import java.util.List;
import java.util.Objects;

/**
 * Self-contained, framework-neutral paginated result contract.
 */
public record PageResult<T>(List<T> items, long total, int page, int size, long totalPages) {

    public PageResult {
        items = List.copyOf(Objects.requireNonNull(items, "items must not be null"));
        if (total < 0) {
            throw new IllegalArgumentException("total must not be negative");
        }
        if (page < 1) {
            throw new IllegalArgumentException("page must be at least 1");
        }
        if (size < 1) {
            throw new IllegalArgumentException("size must be at least 1");
        }
        if (totalPages < 0) {
            throw new IllegalArgumentException("totalPages must not be negative");
        }
    }

    public PageResult(List<T> items, long total, int page, int size) {
        this(items, total, page, size, total == 0 ? 0L : (total + size - 1) / size);
    }
}
