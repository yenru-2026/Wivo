import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Scanner;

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
// 1. Load Users
        File f1 = new File(USERS_FILE);
        if (f1.exists()) {
            try (Scanner sc = new Scanner(f1)) {
                while (sc.hasNextLine()) {
                    String[] p = sc.nextLine().split("\\|", -1);
                    if (p.length < 5) continue;
                    if (p[3].equals("PATIENT")) {
                        controller.addPatient(new Patient(p[0], p[1], p[2], p[4]));
                    } else if (p[3].equals("CAREGIVER")) {
                        controller.addCaregiver(new Caregiver(p[0], p[1], p[2], ""));
                    }
                }
            } catch (IOException e) {
                System.out.println("Error loading users.");
            }
        }

        // 2. Load Caregiver links
        File f2 = new File(CAREGIVERS_FILE);
        if (f2.exists()) {
            try (Scanner sc = new Scanner(f2)) {
                while (sc.hasNextLine()) {
                    String[] p = sc.nextLine().split("\\|", -1);
                    if (p.length < 3) continue;
                    Caregiver c = controller.findCaregiver(p[0]);
                    if (c != null) {
                        c.setPhone(p[2]);
                        c.addPatientId(p[1]);
                    }
                    Patient pat = controller.findPatient(p[1]);
                    if (pat != null) {
                        pat.setCaregiverId(p[0]);
                    }
                }
            } catch (IOException e) {
                System.out.println("Error loading caregivers.");
            }
        }

        // 3. Load Medications
        File f3 = new File(MEDICINES_FILE);
        if (f3.exists()) {
            try (Scanner sc = new Scanner(f3)) {
                while (sc.hasNextLine()) {
                    Medication m = Medication.fromLine(sc.nextLine());
                    if (m != null) {
                        Patient pat = controller.findPatient(m.getPatientId());
                        if (pat != null) {
                            pat.addMedication(m);
                        }
                    }
                }
            } catch (IOException e) {
                System.out.println("Error loading medicines.");
            }
        }

        // 4. Load Dose Logs
        File f4 = new File(DOSE_LOG_FILE);
        if (f4.exists()) {
            try (Scanner sc = new Scanner(f4)) {
                while (sc.hasNextLine()) {
                    DoseLog log = DoseLog.fromLine(sc.nextLine());
                    if (log != null) {
                        controller.addLog(log);
                    }
                }
            } catch (IOException e) {
                System.out.println("Error loading dose logs.");
            }
        }
    }

    /**
     * TODO (Member 3): write all users, caregiver links, medicines and dose logs
     * back to the four files in the formats above.
     */
    public void saveAll(PillBoxController controller) {
        // TODO
new File("data").mkdirs();

        // Clear all 4 files first so we don't duplicate old data
        clearFile(USERS_FILE);
        clearFile(CAREGIVERS_FILE);
        clearFile(MEDICINES_FILE);
        clearFile(DOSE_LOG_FILE);

// Save Patients & their Medications
        for (int i = 0; i < controller.getPatientCount(); i++) {
            Patient p = controller.getPatient(i);
            appendLine(USERS_FILE, p.getId() + "|" + p.getName() + "|" + p.getPassword() + "|PATIENT|" + p.getAlarmMode());

            for (int j = 0; j < p.getMedCount(); j++) {
                appendLine(MEDICINES_FILE, p.getMedication(j).toLine());
            }
        }

        // Save Caregivers & their Patient links
        for (int i = 0; i < controller.getCaregiverCount(); i++) {
            Caregiver c = controller.getCaregiver(i);
            appendLine(USERS_FILE, c.getId() + "|" + c.getName() + "|" + c.getPassword() + "|CAREGIVER|-");

            for (int j = 0; j < c.getPatientCount(); j++) {
                appendLine(CAREGIVERS_FILE, c.getId() + "|" + c.getPatientId(j) + "|" + c.getPhone());
            }
        }

        // Save Dose Logs
        for (int i = 0; i < controller.getLogCount(); i++) {
            appendLine(DOSE_LOG_FILE, controller.getLog(i).toLine());
        }
    }

    private void clearFile(String path) {
        try (FileWriter fw = new FileWriter(path, false)) {
            // Opening with false clears the file
        } catch (IOException e) {
            System.out.println("Could not reset " + path + ".");
        }
    }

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
