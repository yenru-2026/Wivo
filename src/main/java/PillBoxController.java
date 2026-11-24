/**
 * Main controller: start menu, login, simulated clock and the feature methods
 * that the Patient and Caregiver menus call.
 * Owner: Member 1 (Core and schedule). Methods marked TODO name the member who fills them in.
 */
public class PillBoxController {

    private Patient[] patients = new Patient[50];
    private int patientCount = 0;
    private Caregiver[] caregivers = new Caregiver[50];
    private int caregiverCount = 0;
    private DoseLog[] logs = new DoseLog[1000];
    private int logCount = 0;

    private String currentDay = "MON";     // simulated day
    private String currentTime = "08:00";  // simulated time

    private AlarmSchedule schedule = new AlarmSchedule();
    private AlertManager alerts = new AlertManager();
    private FileManager files = new FileManager();
    private ReportGenerator reports = new ReportGenerator();
    private AIHelper ai = new AIHelper();

    // ---------- storage helpers (used by FileManager too) ----------

    public boolean addPatient(Patient p) {
        if (patientCount >= patients.length) return false;
        patients[patientCount] = p;
        patientCount++;
        return true;
    }

    public boolean addCaregiver(Caregiver c) {
        if (caregiverCount >= caregivers.length) return false;
        caregivers[caregiverCount] = c;
        caregiverCount++;
        return true;
    }

    public boolean addLog(DoseLog d) {
        if (logCount >= logs.length) return false;
        logs[logCount] = d;
        logCount++;
        return true;
    }

    public Patient getPatient(int index) { return patients[index]; }
    public int getPatientCount() { return patientCount; }
    public Caregiver getCaregiver(int index) { return caregivers[index]; }
    public int getCaregiverCount() { return caregiverCount; }
    public DoseLog getLog(int index) { return logs[index]; }
    public int getLogCount() { return logCount; }

    public Patient findPatient(String id) {
        for (int i = 0; i < patientCount; i++) {
            if (patients[i].getId().equals(id)) return patients[i];
        }
        return null;
    }

    public Caregiver findCaregiver(String id) {
        for (int i = 0; i < caregiverCount; i++) {
            if (caregivers[i].getId().equals(id)) return caregivers[i];
        }
        return null;
    }

    // ---------- main loop ----------

    /** Runs the program: load data, show the start menu, save on exit. */
    public void run() {
        files.loadAll(this);
        if (patientCount == 0 && caregiverCount == 0) {
            loadDemoData();
        }
        int choice;
        do {
            System.out.println("\n===== SMART PILL BOX SIMULATOR =====");
            System.out.println("Simulated time: " + currentDay + " " + currentTime);
            System.out.println("1. Login");
            System.out.println("2. Register account");
            System.out.println("3. Set simulated day and time");
            System.out.println("0. Exit");
            choice = InputHelper.readInt("Choose: ", 0, 3);
            switch (choice) {
                case 1: login(); break;
                case 2: registerAccount(); break;
                case 3: simulateTime(); break;
                case 0: files.saveAll(this); System.out.println("Data saved. Goodbye."); break;
                default: break;
            }
        } while (choice != 0);
    }

    /** Temporary accounts so the team can test before file loading works. */
    private void loadDemoData() {
        Patient ali = new Patient("P001", "Ali", "1234", "LOUD");
        Caregiver siti = new Caregiver("C001", "Siti", "1234", "012-3456789");
        ali.setCaregiverId("C001");
        siti.addPatientId("P001");
        ali.addMedication(new Medication("M001", "P001", "Metformin", "500mg",
                "08:00", "DAILY", 6, "May cause nausea"));
        addPatient(ali);
        addCaregiver(siti);
    }

    /** Asks for id and password, then opens that user's menu. */
    private void login() {
        String id = InputHelper.readLine("User id: ");
        String pw = InputHelper.readLine("Password: ");
        User user = findPatient(id);
        if (user == null) {
            user = findCaregiver(id);
        }
        if (user != null && user.checkPassword(pw)) {
            user.showMenu(this);
        } else {
            System.out.println("Wrong id or password.");
        }
    }

    /** TODO (Member 2): create a new Patient or Caregiver account with validated input. */
    private void registerAccount() {
        System.out.println("TODO: register account (Member 2).");
    }

    /** Lets the tester set the simulated day and time so alarms can be shown in a demo. */
    public void simulateTime() {
        for (int i = 0; i < 7; i++) {
            System.out.println((i + 1) + ". " + AlarmSchedule.DAYS[i]);
        }
        int d = InputHelper.readInt("Choose day: ", 1, 7);
        String t = InputHelper.readLine("Time (HH:mm, e.g. 08:00): ");
        if (!t.matches("([01][0-9]|2[0-3]):[0-5][0-9]")) {
            System.out.println("Invalid time format. Time not changed.");
            return;
        }
        currentDay = AlarmSchedule.DAYS[d - 1];
        currentTime = t;
        System.out.println("Simulated time is now " + currentDay + " " + currentTime + ".");
        // TODO (Member 1): for every patient, call schedule.checkDue(...) and triggerAlarm(...).
    }

    /** TODO (Member 1): print an alarm using the patient's alarm mode, then ask Taken/Skipped. */
    public void triggerAlarm(Patient p, Medication m) {
        System.out.println("*** ALARM [" + p.getAlarmMode() + "]: time to take "
                + m.getName() + " " + m.getDose() + " ***");
    }

    // ---------- patient features ----------

    /** Shows the medicines due today. */
    public void showSchedule(Patient p) {
        schedule.rebuild(p);
        Compartment c = schedule.getCompartment(currentDay);
        System.out.println("\nCompartment " + currentDay + ":");
        if (c.getMedCount() == 0) {
            System.out.println("No medicine today.");
            return;
        }
        for (int i = 0; i < c.getMedCount(); i++) {
            Medication m = c.getMedication(i);
            System.out.println("- " + m.getTime() + "  " + m.getName() + " " + m.getDose()
                    + "  (stock: " + m.getStock() + ")");
            if (!m.getRemarks().isEmpty()) {
                System.out.println("    Note: " + m.getRemarks());
            }
        }
    }

    /**
     * TODO (Member 3): choose a medicine, add a TAKEN DoseLog, call deductStock(),
     * and if isLowStock() send alerts.lowStockAlert(...) to the linked caregiver.
     */
    public void confirmDose(Patient p) {
        System.out.println("TODO: confirm dose (Member 3).");
    }

    /** Prints this patient's dose history. */
    public void showHistory(Patient p) {
        boolean found = false;
        for (int i = 0; i < logCount; i++) {
            if (logs[i].getPatientId().equals(p.getId())) {
                System.out.println(logs[i]);
                found = true;
            }
        }
        if (!found) {
            System.out.println("No dose history yet.");
        }
    }

    /** Example of the AI flow: build prompt, ask, log, fallback on AIServiceException. */
    public void askHabitTips(Patient p) {
        int taken = countStatus(p.getId(), "TAKEN");
        int missed = countStatus(p.getId(), "MISSED");
        String prompt = "A patient took " + taken + " doses and missed " + missed
                + " doses recently. Give 3 short, friendly habit tips to help remember"
                + " medicine. Do not suggest doses or changing medicine. Use plain text.";
        try {
            String reply = ai.ask(prompt);
            ai.logReply(p.getId(), prompt, reply);
            System.out.println("\nAI coach:\n" + reply);
        } catch (AIServiceException e) {
            System.out.println("AI coach is unavailable (" + e.getMessage() + ").");
            System.out.println("Tip: keep your pill box next to something you use daily.");
        }
        System.out.println("(General tips only. Ask your doctor or pharmacist for medical advice.)");
    }

    /** Simulated emergency: sends a message to the linked caregiver. */
    public void pressEmergency(Patient p) {
        Caregiver c = findCaregiver(p.getCaregiverId());
        if (c == null) {
            System.out.println("No caregiver linked to this patient.");
            return;
        }
        alerts.sendAlert(c, "EMERGENCY: " + p.getName() + " pressed the emergency button.");
    }

    // ---------- caregiver features ----------

    /** TODO (Member 2): create a patient, link it to this caregiver and the caregiver to it. */
    public void registerPatient(Caregiver c) {
        System.out.println("TODO: register patient (Member 2).");
    }

    /** TODO (Member 3): add or edit a Medication for one of the caregiver's patients. */
    public void updateMedicines(Caregiver c) {
        System.out.println("TODO: add/update medicines (Member 3).");
    }

    /** Prints stock for every medicine of the caregiver's patients. */
    public void checkStock(Caregiver c) {
        for (int i = 0; i < c.getPatientCount(); i++) {
            Patient p = findPatient(c.getPatientId(i));
            if (p == null) continue;
            System.out.println("Patient " + p.getName() + ":");
            for (int m = 0; m < p.getMedCount(); m++) {
                Medication med = p.getMedication(m);
                String flag = med.isLowStock() ? "  <-- LOW STOCK" : "";
                System.out.println("  " + med.getName() + ": " + med.getStock() + " left" + flag);
            }
        }
    }

    /** TODO (Member 3): read logs/caregiver_alerts.txt and show alerts for this caregiver. */
    public void showMissedAlerts(Caregiver c) {
        System.out.println("TODO: show alerts (Member 3).");
    }

    /** Prints the dose log of every patient this caregiver looks after. */
    public void showDoseLog(Caregiver c) {
        for (int i = 0; i < logCount; i++) {
            if (c.looksAfter(logs[i].getPatientId())) {
                System.out.println(logs[i].getPatientId() + "  " + logs[i]);
            }
        }
    }

    /** TODO (Member 4): build report with reports.generateWeeklyReport(...) and save it. */
    public void showWeeklyReport(Caregiver c) {
        System.out.println("TODO: weekly report (Member 4).");
    }

    /** TODO (Member 4): AI summary of a patient's week, with fallback. See askHabitTips. */
    public void askAISummary(Caregiver c) {
        System.out.println("TODO: AI summary (Member 4).");
    }

    // ---------- helper ----------

    /** Counts a patient's DoseLog records with the given status. */
    private int countStatus(String patientId, String status) {
        int count = 0;
        for (int i = 0; i < logCount; i++) {
            if (logs[i].getPatientId().equals(patientId) && logs[i].getStatus().equals(status)) {
                count++;
            }
        }
        return count;
    }
}
