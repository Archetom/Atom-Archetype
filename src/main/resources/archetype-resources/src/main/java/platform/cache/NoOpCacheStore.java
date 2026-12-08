package ${package}.platform.cache;

import ${package}.platform.domain.TenantId;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/**
 * Default cache adapter active when {@code atom.redis.enabled=false}.
 *
 * <p>Still validates tenant and key contracts so defects surface identically without Redis.</p>
 */
@Component
@ConditionalOnProperty(name = "atom.redis.enabled", havingValue = "false", matchIfMissing = true)
public class NoOpCacheStore implements CacheStore {

    @Override
    public <T> Optional<T> get(TenantId tenantId, String namespace, String key, Class<T> type) {
        CacheStore.scopedKey(tenantId, namespace, key);
        Objects.requireNonNull(type, "type must not be null");
        return Optional.empty();
    }

    @Override
    public void put(TenantId tenantId, String namespace, String key, Object value, Duration ttl) {
        CacheStore.scopedKey(tenantId, namespace, key);
        Objects.requireNonNull(value, "value must not be null");
    }

    @Override
    public void evict(TenantId tenantId, String namespace, String key) {
        CacheStore.scopedKey(tenantId, namespace, key);
    }
}
