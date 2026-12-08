package src;

/**
 * Custom exception thrown when a user enters an invalid UM matric number
 * or unrecognized owner/admin access code.
 */
public class InvalidMatricException extends Exception {
    public InvalidMatricException(String message) {
        super(message);
    }
}