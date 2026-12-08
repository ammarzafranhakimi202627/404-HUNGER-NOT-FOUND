package src;

/**
 * Custom exception thrown when no open UM eateries match the search criteria
 * or when an admin targets a cafe name that does not exist in the array.
 */
public class CafeNotFoundException extends Exception {
    public CafeNotFoundException(String message) {
        super(message);
    }
}
