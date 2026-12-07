import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Scanner;

/**
 * Loads and saves all data from .txt files so nothing is lost on restart.
 * Owner: Member 3 (Data, files and alerts).
 *
 * File formats (one record per line, fields separated by '|'):
 *   data/users.txt       id|name|username|password|role|alarmMode   (6th field is the
 *                       alarm mode for patients; the phone number for caregivers,
 *                       or "-" if unknown - old files stay readable)
 *                       OLDER 5-field lines (id|name|password|role|alarmMode) are
 *                       still loaded: the username then defaults to the system id.
 *   data/caregivers.txt  caregiverId|patientId|phone
 *   data/medicines.txt   medicineId|patientId|name|dose|time|days|stock|remarks
 *   data/dose_log.txt    patientId|medicine|date|time|status
 *   data/health_images/records.txt  recordId|patientId|category|imagePath|
 *                       uploadDate|observation|notes   (AI Visual Health Observation)
 */
public class FileManager {

    public static final String USERS_FILE = "data/users.txt";
    public static final String CAREGIVERS_FILE = "data/caregivers.txt";
    public static final String MEDICINES_FILE = "data/medicines.txt";
    public static final String DOSE_LOG_FILE = "data/dose_log.txt";
    /** AI Visual Health Observation records, one line per upload:
     *  recordId|patientId|category|imagePath|uploadDate|observation|notes */
    public static final String HEALTH_RECORDS_FILE = "data/health_images/records.txt";
    /** Folder where the uploaded photos themselves are stored. */
    public static final String HEALTH_IMAGES_DIR = "data/health_images";
    /** One line: day|time (e.g. MON|08:15). Written when the simulated clock changes. */
    public static final String SETTINGS_FILE = "data/settings.txt";
    /** Marker file: exists once the app has run before, so demo accounts are
     *  created only on a TRUE first run - never after a data reset. */
    public static final String DEMO_FLAG_FILE = "data/demo.txt";

    /**
     * Reads the data files and fills the controller's arrays using
     * controller.addPatient(...), addCaregiver(...), addLog(...) and
     * controller.addHealthImage(...). If a file does not exist yet, just
     * skip it (first run).
     */
    public void loadAll(PillBoxController controller) {
        // 1. Load Users
        File f1 = new File(USERS_FILE);
        if (f1.exists()) {
            try (Scanner sc = new Scanner(f1)) {
                while (sc.hasNextLine()) {
                    String[] p = sc.nextLine().split("\\|", -1);
                    // New format: id|name|username|password|role|extra (6+ fields).
                    // Old format:  id|name|password|role|extra    (5 fields) - the
                    // username then defaults to the id, so old accounts keep working.
                    if (p.length >= 6) {
                        if (p[4].equals("PATIENT")) {
                            controller.addPatient(new Patient(p[0], p[1], p[3], p[5]));
                        } else if (p[4].equals("CAREGIVER")) {
                            String phone = "-".equals(p[5]) ? "" : p[5];
                            controller.addCaregiver(new Caregiver(p[0], p[1], p[3], phone));
                        } else {
                            continue;
                        }
                        // Set the chosen username (index 2).
                        User loaded = p[4].equals("PATIENT")
                                ? controller.findPatient(p[0])
                                : controller.findCaregiver(p[0]);
                        if (loaded != null) {
                            loaded.setUsername(p[2].isEmpty() ? p[0] : p[2]);
                        }
                    } else if (p.length == 5) {
                        // Legacy line: migrate by defaulting the username to the id.
                        if (p[3].equals("PATIENT")) {
                            controller.addPatient(new Patient(p[0], p[1], p[2], p[4]));
                        } else if (p[3].equals("CAREGIVER")) {
                            String phone = "-".equals(p[4]) ? "" : p[4];
                            controller.addCaregiver(new Caregiver(p[0], p[1], p[2], phone));
                        }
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
                        if (c.getPhone().isEmpty()) {
                            c.setPhone(p[2]);
                        }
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

        // 5. Load AI Visual Health Observation records (skips a missing
        //    file on first run, exactly like the other loaders).
        File f5 = new File(HEALTH_RECORDS_FILE);
        if (f5.exists()) {
            try (Scanner sc = new Scanner(f5)) {
                while (sc.hasNextLine()) {
                    HealthImageRecord r = HealthImageRecord.fromLine(sc.nextLine());
                    if (r != null) {
                        controller.addHealthImage(r);
                    }
                }
            } catch (IOException e) {
                System.out.println("Error loading health image records.");
            }
        }
    }

    /**
     * Loads the simulated day and time saved by saveSimulatedTime.
     * Returns {day, time} or null if no settings file exists yet (first run
     * or the clock was never changed) - the caller then keeps its default.
     */
    public String[] loadSimulatedTime() {
        File f = new File(SETTINGS_FILE);
        if (!f.exists()) {
            return null;
        }
        try (Scanner sc = new Scanner(f)) {
            if (sc.hasNextLine()) {
                String[] p = sc.nextLine().split("\\|", -1);
                if (p.length >= 2 && !p[0].trim().isEmpty() && !p[1].trim().isEmpty()) {
                    String[] result = new String[2];
                    result[0] = p[0].trim();
                    result[1] = p[1].trim();
                    return result;
                }
            }
        } catch (IOException e) {
            System.out.println("Error loading settings.");
        }
        return null;
    }

    /**
     * Saves the simulated day and time (one line "day|time"). Called whenever
     * the clock changes and at exit, so the GUI reopens with the last clock.
     */
    public void saveSimulatedTime(String day, String time) {
        new File("data").mkdirs();
        replaceFile(SETTINGS_FILE, day + "|" + time + System.lineSeparator());
    }

    /** True once the app has ever created data (first-run marker exists). */
    public boolean hasRunBefore() {
        return new File(DEMO_FLAG_FILE).exists();
    }

    /** Writes the first-run marker so demo accounts are never re-created after a reset. */
    public void markHasRun() {
        try {
            new File("data").mkdirs();
            new java.io.FileOutputStream(DEMO_FLAG_FILE).close();
        } catch (IOException e) {
            System.out.println("Could not write " + DEMO_FLAG_FILE + ".");
        }
    }

    /**
     * Resets ALL application data: the four data files are emptied (the files
     * themselves are kept), the alert log is emptied, the first-run marker is
     * created so demo data is NOT re-inserted on the next start, and the
     * simulated clock file is removed (defaults back to MON 08:00).
     * Source code, reports and unrelated files are untouched.
     */
    public void resetAllData() {
        new File("data").mkdirs();
        new File("logs").mkdirs();
        replaceFile(USERS_FILE, "");
        replaceFile(CAREGIVERS_FILE, "");
        replaceFile(MEDICINES_FILE, "");
        replaceFile(DOSE_LOG_FILE, "");
        replaceFile(AlertManager.ALERT_FILE, "");
        File settings = new File(SETTINGS_FILE);
        if (settings.exists()) {
            settings.delete();
        }
        markHasRun();   // empty must stay empty - no demo data resurrection

        // Health image records are cleared too: after a reset, reused patient
        // ids (e.g. a new P001) must not be associated with the previous
        // patient's photos and observations. The records file is emptied and
        // the saved image files are deleted. Missing files/folder are fine.
        new File(HEALTH_IMAGES_DIR).mkdirs();
        File recordsFile = new File(HEALTH_RECORDS_FILE);
        if (recordsFile.exists()) {
            replaceFile(HEALTH_RECORDS_FILE, "");
        }
        File[] images = new File(HEALTH_IMAGES_DIR).listFiles();
        int failed = 0;
        StringBuilder failedNames = new StringBuilder();
        if (images != null) {
            for (int i = 0; i < images.length; i++) {
                String name = images[i].getName().toLowerCase();
                if (images[i].isFile()
                        && (name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png"))) {
                    if (!images[i].delete()) {
                        // A locked/undeletable file must be REPORTED, not
                        // silently treated as a successful reset.
                        failed++;
                        failedNames.append("  - ").append(images[i].getName()).append("\n");
                    }
                }
            }
        }
        if (failed > 0) {
            System.out.println("WARNING: reset could not delete " + failed
                    + " image file(s) in " + HEALTH_IMAGES_DIR + ":");
            System.out.print(failedNames);
        }
    }

    /**
     * Writes all users, caregiver links, medicines, dose logs and AI Visual
     * Health Observation records back to the files in the formats above.
     *
     * Writes each file completely in one go: the new content is built first and
     * written to a temporary file, then the temporary file replaces the old one.
     * The old file is never emptied before the new content is safely on disk,
     * so a crash or power loss in the middle of saving cannot wipe the data.
     */
    public void saveAll(PillBoxController controller) {
        new File("data").mkdirs();

        StringBuilder users = new StringBuilder();
        StringBuilder links = new StringBuilder();
        StringBuilder medicines = new StringBuilder();
        StringBuilder doseLogs = new StringBuilder();
        StringBuilder healthRecords = new StringBuilder();

        // Save Patients & their Medications
        for (int i = 0; i < controller.getPatientCount(); i++) {
            Patient p = controller.getPatient(i);
            users.append(p.getId()).append("|").append(p.getName()).append("|")
                    .append(p.getUsername()).append("|").append(p.getPassword())
                    .append("|PATIENT|").append(p.getAlarmMode())
                    .append(System.lineSeparator());

            for (int j = 0; j < p.getMedCount(); j++) {
                medicines.append(p.getMedication(j).toLine()).append(System.lineSeparator());
            }
        }

        // Save Caregivers & their Patient links
        for (int i = 0; i < controller.getCaregiverCount(); i++) {
            Caregiver c = controller.getCaregiver(i);
            users.append(c.getId()).append("|").append(c.getName()).append("|")
                    .append(c.getUsername()).append("|").append(c.getPassword())
                    .append("|CAREGIVER|").append(c.getPhone())
                    .append(System.lineSeparator());

            for (int j = 0; j < c.getPatientCount(); j++) {
                links.append(c.getId()).append("|").append(c.getPatientId(j)).append("|")
                        .append(c.getPhone()).append(System.lineSeparator());
            }
        }

        // Save Dose Logs
        for (int i = 0; i < controller.getLogCount(); i++) {
            doseLogs.append(controller.getLog(i).toLine()).append(System.lineSeparator());
        }

        // Save AI Visual Health Observation records
        for (int i = 0; i < controller.getHealthImageCount(); i++) {
            healthRecords.append(controller.getHealthImage(i).toLine())
                    .append(System.lineSeparator());
        }

        replaceFile(USERS_FILE, users.toString());
        replaceFile(CAREGIVERS_FILE, links.toString());
        replaceFile(MEDICINES_FILE, medicines.toString());
        replaceFile(DOSE_LOG_FILE, doseLogs.toString());
        if (controller.getHealthImageCount() > 0) {
            new File(HEALTH_IMAGES_DIR).mkdirs();
            replaceFile(HEALTH_RECORDS_FILE, healthRecords.toString());
        }
    }

    /**
     * Safely replaces one data file. The new content is first written to
     * "<path>.tmp"; only after that succeeds is the old file replaced by it.
     * If anything fails, the old file is left untouched and the problem is
     * reported (never silently ignored).
     */
    private void replaceFile(String path, String content) {
        File tmp = new File(path + ".tmp");
        File target = new File(path);
        try (FileWriter fw = new FileWriter(tmp)) {
            fw.write(content);
        } catch (IOException e) {
            System.out.println("Could not write " + tmp.getName() + ". " + path + " was NOT updated.");
            return;
        }
        if (target.exists()) {
            if (!target.delete()) {
                System.out.println("Could not replace " + path + " (old file locked?). Data NOT updated.");
                tmp.delete();
                return;
            }
        }
        if (!tmp.renameTo(target)) {
            System.out.println("Could not finish saving " + path + ". Data NOT updated.");
        }
    }

    /** Appends one line to a file (used by classes outside FileManager too). */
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
