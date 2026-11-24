/** Thrown when a medicine id does not exist for the patient. */
public class MedicationNotFoundException extends PillBoxException {

    public MedicationNotFoundException(String message) {
        super(message);
    }
}
