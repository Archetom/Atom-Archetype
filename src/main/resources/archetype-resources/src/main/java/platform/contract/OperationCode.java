package ${package}.platform.contract;

/**
 * Identifies a named application use-case operation for structured logging and error codes.
 */
public interface OperationCode {

    String code();

    String description();
}
