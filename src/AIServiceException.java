package src;

/**
 * Custom exception thrown when the Gemini API key is missing,
 * invalid, or the external AI service cannot be reached.
 */
public class AIServiceException extends Exception {
    public AIServiceException(String message) {
        super(message);
    }

    public AIServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}

