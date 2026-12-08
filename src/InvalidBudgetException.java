package src;

/**
 * Custom exception thrown when weekly food budget or meals per day
 * fall outside valid positive bounds.
 */
public class InvalidBudgetException extends Exception {
    public InvalidBudgetException(String message) {
        super(message);
    }
}