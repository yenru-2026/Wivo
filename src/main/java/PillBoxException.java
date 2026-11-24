/**
 * Parent of all our custom exceptions, so a menu or GUI can catch them in one place.
 * Owner: Member 3 (custom exceptions). Subclasses: InvalidInputException,
 * MedicationNotFoundException, LoginFailedException, OutOfStockException.
 */
public class PillBoxException extends Exception {

    public PillBoxException(String message) {
        super(message);
    }
}
