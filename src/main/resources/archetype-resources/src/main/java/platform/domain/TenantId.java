package ${package}.platform.domain;

/**
 * Verified tenant identifier passed explicitly across use cases, aggregates, repositories, and caches.
 *
 * <p>Never constructed from unverified request payloads; invalid values indicate a broken server invariant.</p>
 */
public record TenantId(long value) {

    public TenantId {
        if (value <= 0) {
            throw new IllegalArgumentException("TenantId must be positive");
        }
    }
}
