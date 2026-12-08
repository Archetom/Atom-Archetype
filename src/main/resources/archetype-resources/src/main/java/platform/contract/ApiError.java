package ${package}.platform.contract;

/**
 * Stable public error payload returned for HTTP 4xx and 5xx failures.
 *
 * @param errCode   stable structured error code (e.g. {@code DE01B9999101})
 * @param errMsg    safe client-facing description; never leaks raw internal exceptions or stack traces
 * @param requestId correlated {@code X-Request-Id} for log diagnosis
 */
public record ApiError(String errCode, String errMsg, String requestId) {
}
