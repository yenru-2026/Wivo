/** Thrown when a value typed or chosen by the user is not valid (empty, wrong format, duplicate id). */
public class InvalidInputException extends PillBoxException {

    public InvalidInputException(String message) {
        super(message);
    }
}
