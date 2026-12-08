package ${package}.platform.cache;

import ${package}.platform.domain.TenantId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/**
 * Redis-backed {@link CacheStore} active when {@code atom.redis.enabled=true}.
 *
 * <p>Redis remains non-authoritative: serialization or connectivity errors degrade to cache misses
 * and log diagnostics without failing database-authoritative requests.</p>
 */
@Component
@ConditionalOnProperty(name = "atom.redis.enabled", havingValue = "true")
public class RedisCacheStore implements CacheStore {

    private static final Logger log = LoggerFactory.getLogger(RedisCacheStore.class);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisCacheStore(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = Objects.requireNonNull(redisTemplate, "redisTemplate must not be null");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
    }

    @Override
    public <T> Optional<T> get(TenantId tenantId, String namespace, String key, Class<T> type) {
        String fullKey = CacheStore.scopedKey(tenantId, namespace, key);
        Objects.requireNonNull(type, "type must not be null");
        try {
            String raw = redisTemplate.opsForValue().get(fullKey);
            if (raw == null) {
                return Optional.empty();
            }
            return Optional.ofNullable(objectMapper.readValue(raw, type));
        } catch (Exception exception) {
            log.error("Redis cache read failed: namespace={}", namespace, exception);
            return Optional.empty();
        }
    }

    @Override
    public void put(TenantId tenantId, String namespace, String key, Object value, Duration ttl) {
        String fullKey = CacheStore.scopedKey(tenantId, namespace, key);
        Objects.requireNonNull(value, "value must not be null");
        try {
            String json = objectMapper.writeValueAsString(value);
            if (ttl != null) {
                redisTemplate.opsForValue().set(fullKey, json, ttl);
            } else {
                redisTemplate.opsForValue().set(fullKey, json);
            }
        } catch (Exception exception) {
            log.error("Redis cache write failed: namespace={}", namespace, exception);
        }
    }

    @Override
    public void evict(TenantId tenantId, String namespace, String key) {
        String fullKey = CacheStore.scopedKey(tenantId, namespace, key);
        try {
            redisTemplate.delete(fullKey);
        } catch (Exception exception) {
            log.error("Redis cache eviction failed: namespace={}", namespace, exception);
        }
    }
}
