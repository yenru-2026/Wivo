/** Thrown when a dose is confirmed but the medicine has no pills left. */
public class OutOfStockException extends PillBoxException {

    public OutOfStockException(String message) {
        super(message);
    }
}
