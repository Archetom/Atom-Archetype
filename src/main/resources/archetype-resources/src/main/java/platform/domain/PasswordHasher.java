package ${package}.platform.domain;

/**
 * Domain port for one-way password hashing and verification.
 */
public interface PasswordHasher {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String encodedHash);
}
