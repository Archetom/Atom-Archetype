package ${package}.platform.cache;

import ${package}.platform.domain.TenantId;

import java.time.Duration;
import java.util.Optional;

/**
 * Tenant-scoped cache output port.
 *
 * <p>Every cache operation requires an explicit {@link TenantId} so cross-tenant cache poisoning
 * or unscoped reads are rejected at compile and runtime.</p>
 */
public interface CacheStore {

    <T> Optional<T> get(TenantId tenantId, String namespace, String key, Class<T> type);

    void put(TenantId tenantId, String namespace, String key, Object value, Duration ttl);

    void evict(TenantId tenantId, String namespace, String key);

    static String scopedKey(TenantId tenantId, String namespace, String key) {
        if (tenantId == null) {
            throw new IllegalArgumentException("TenantId is required for cache operations");
        }
        if (namespace == null || namespace.isBlank()) {
            throw new IllegalArgumentException("Cache namespace must not be blank");
        }
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Cache key must not be blank");
        }
        return "tenant:" + tenantId.value() + ":" + namespace.trim() + ":" + key.trim();
    }
}
