package ${package}.platform.web;

import ${package}.platform.contract.ApiError;
import ${package}.platform.contract.ErrorCode;
import ${package}.platform.contract.NonRetryableAppException;
import ${package}.platform.domain.AggregateVersionConflictException;
import ${package}.platform.domain.InvalidValueException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class RestExceptionAdviceTest {

    private final RestExceptionAdvice advice = new RestExceptionAdvice();

    @Test
    void mapsDomainAndApplicationExceptionsToExpectedHttpStatuses() {
        ResponseEntity<ApiError> invalid = advice.handleDomainException(new InvalidValueException("Invalid email"));
        assertEquals(HttpStatus.BAD_REQUEST, invalid.getStatusCode());
        assertEquals("Invalid email", invalid.getBody().errMsg());

        ResponseEntity<ApiError> conflict = advice.handleDomainException(new AggregateVersionConflictException());
        assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());

        ResponseEntity<ApiError> forbidden = advice.handleAppException(
                new NonRetryableAppException(ErrorCode.ACCESS_DENIED, "Forbidden", "1001", null));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
        assertEquals("DE01B1001103", forbidden.getBody().errCode());
    }

    @Test
    void masksInternalExceptionDetailsOnUnexpectedFailures() {
        ResponseEntity<ApiError> unexpected = advice.handleUnexpected(
                new IllegalArgumentException("secret-db-password-in-internal-error"));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, unexpected.getStatusCode());
        assertNotNull(unexpected.getBody());
        assertEquals(ErrorCode.UNKNOWN.defaultMessage(), unexpected.getBody().errMsg());
    }

    @Test
    void requestIdFilterReplacesMalformedHeaderValues() {
        assertEquals("req-123_abc", RequestIdFilter.resolveRequestId("req-123_abc"));
        String sanitized = RequestIdFilter.resolveRequestId("bad\nlog-injection");
        assertNotEquals("bad\nlog-injection", sanitized);
    }
}
