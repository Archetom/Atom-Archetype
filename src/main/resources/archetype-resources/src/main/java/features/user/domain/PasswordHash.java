package ${package}.features.user.domain;

/**
 * Opaque persisted password hash.
 *
 * <p>Never constructed directly from caller input; invalid values throw
 * {@link IllegalArgumentException} (internal programming defect -> HTTP 500).</p>
 */
public record PasswordHash(String value) {

    public PasswordHash {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("PasswordHash must not be blank");
        }
    }

    public static PasswordHash fromTrustedHash(String hash) {
        return new PasswordHash(hash);
    }

    @Override
    public String toString() {
        return "[PROTECTED]";
    }
}
