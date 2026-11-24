import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

/**
 * Loads and saves all data from .txt files so nothing is lost on restart.
 * Owner: Member 3 (Data, files and alerts).
 *
 * File formats (one record per line, fields separated by '|'):
 *   data/users.txt       id|name|password|role|alarmMode      (alarmMode is - for caregivers)
 *   data/caregivers.txt  caregiverId|patientId|phone
 *   data/medicines.txt   medicineId|patientId|name|dose|time|days|stock|remarks
 *   data/dose_log.txt    patientId|medicine|date|time|status
 */
public class FileManager {

    public static final String USERS_FILE = "data/users.txt";
    public static final String CAREGIVERS_FILE = "data/caregivers.txt";
    public static final String MEDICINES_FILE = "data/medicines.txt";
    public static final String DOSE_LOG_FILE = "data/dose_log.txt";

    /**
     * TODO (Member 3): read the four data files and fill the controller's arrays
     * using controller.addPatient(...), addCaregiver(...), addLog(...).
     * If a file does not exist yet, just skip it (first run).
     * Hint: use Medication.fromLine and DoseLog.fromLine, and Patient.addMedication.
     */
    public void loadAll(PillBoxController controller) {
        // TODO
    }

    /**
     * TODO (Member 3): write all users, caregiver links, medicines and dose logs
     * back to the four files in the formats above.
     */
    public void saveAll(PillBoxController controller) {
        // TODO
    }

    /** Appends one line to a file, creating the parent folder if needed. */
    public void appendLine(String path, String line) {
        File f = new File(path);
        if (f.getParentFile() != null) {
            f.getParentFile().mkdirs();
        }
        try (FileWriter fw = new FileWriter(f, true)) {
            fw.write(line + System.lineSeparator());
        } catch (IOException e) {
            System.out.println("Could not write to " + path + ".");
        }
    }
}
