import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/**
 * The "kitchen" of the program: all the business logic lives here.
 * RULE: business methods take parameters and RETURN results (usually text),
 * or throw a custom exception for invalid cases - they never read keyboard
 * input. The console menus (ConsoleApp, Patient.showMenu, Caregiver.showMenu)
 * and the GUI (GuiMain and its screens) call these methods and decide how to
 * gather input and show the result. getAlertsText is the one documented
 * exception: it reads the saved alert file directly (console-parity view).
 * Owner: Member 1 (Core and schedule).
 */
import java.io.File;
import java.io.IOException;
import java.util.Scanner;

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

    // ---------- start and stop ----------

    /** Loads data from the .txt files. If there is no data yet, creates demo accounts.
     *  Also restores the simulated day/time saved from the last run (if any). */
    public void initialize() {
        files.loadAll(this);
        String[] savedTime = files.loadSimulatedTime();
        if (savedTime != null) {
            // Trust only valid saved values; otherwise keep the MON 08:00 default.
            boolean validDay = false;
            for (int i = 0; i < AlarmSchedule.DAYS.length; i++) {
                if (AlarmSchedule.DAYS[i].equals(savedTime[0])) {
                    validDay = true;
                }
            }
            boolean validTime = savedTime[1] != null
                    && savedTime[1].matches("([01][0-9]|2[0-3]):[0-5][0-9]");
            if (validDay && validTime) {
                currentDay = savedTime[0];
                currentTime = savedTime[1];
            }
        }
        if (patientCount == 0 && caregiverCount == 0 && !files.hasRunBefore()) {
            // Demo accounts only on a TRUE first run (no data and no marker
            // file). After a reset the marker exists, so empty files stay
            // empty instead of getting demo records written back into them.
            loadDemoData();
            files.markHasRun();
        }
    }

    /** Saves all data to the .txt files (call this when the program exits). */
    public void saveAll() {
        files.saveAll(this);
        files.saveSimulatedTime(currentDay, currentTime);
    }

    /**
     * Resets ALL application data after the caller has confirmed:
     * clears users, patients, caregivers, medicines, dose logs and alerts
     * from memory AND from the data files (files are kept, contents emptied),
     * and resets the simulated clock to MON 08:00. Old records cannot
     * reappear in the same session or after a restart, and demo data is
     * NOT re-inserted on the next start.
     */
    public void resetApplicationData() {
        // 1. Clear all in-memory state so nothing old survives this session.
        for (int i = 0; i < patientCount; i++) {
            patients[i] = null;
        }
        patientCount = 0;
        for (int i = 0; i < caregiverCount; i++) {
            caregivers[i] = null;
        }
        caregiverCount = 0;
        for (int i = 0; i < logCount; i++) {
            logs[i] = null;
        }
        logCount = 0;
        // 2. Reset the simulated clock.
        currentDay = "MON";
        currentTime = "08:00";
        // 3. Clear the data files (and the settings + alert logs), keeping the files.
        files.resetAllData();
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

    // ---------- login ----------

    /** Returns the Patient or Caregiver matching this LOGIN (username OR
     *  system id) and password, or throws LoginFailedException. Legacy
     *  accounts have their username defaulted to their id, so old logins
     *  keep working unchanged. */
    public User login(String login, String password) throws LoginFailedException {
        User user = findUserByLogin(login);
        if (user == null || !user.checkPassword(password)) {
            throw new LoginFailedException("Wrong username/id or password.");
        }
        return user;
    }

    /** Finds a user (patient or caregiver) by username OR system id. */
    public User findUserByLogin(String login) {
        Patient p = findPatient(login);
        if (p != null) {
            return p;
        }
        Caregiver c = findCaregiver(login);
        if (c != null) {
            return c;
        }
        // Not an id - try usernames (id login already matched above).
        for (int i = 0; i < patientCount; i++) {
            if (patients[i].getUsername().equals(login)) {
                return patients[i];
            }
        }
        for (int i = 0; i < caregiverCount; i++) {
            if (caregivers[i].getUsername().equals(login)) {
                return caregivers[i];
            }
        }
        return null;
    }

    /** Finds any user with the given USERNAME (for uniqueness checks).
     *  Returns null when the username is free. */
    public User findUserByUsername(String username) {
        for (int i = 0; i < patientCount; i++) {
            if (patients[i].getUsername().equals(username)) {
                return patients[i];
            }
        }
        for (int i = 0; i < caregiverCount; i++) {
            if (caregivers[i].getUsername().equals(username)) {
                return caregivers[i];
            }
        }
        return null;
    }

    // ---------- simulated clock and alarms (Member 1) ----------

    public String getCurrentDay() { return currentDay; }

    public String getCurrentTime() { return currentTime; }

    /** Sets the simulated day (MON to SUN) and time (HH:mm). Throws InvalidInputException if wrong. */
    public void setSimulatedTime(String day, String time) throws InvalidInputException {
        boolean validDay = false;
        for (int i = 0; i < AlarmSchedule.DAYS.length; i++) {
            if (AlarmSchedule.DAYS[i].equals(day)) {
                validDay = true;
            }
        }
        if (!validDay) {
            throw new InvalidInputException("Day must be MON, TUE, WED, THU, FRI, SAT or SUN.");
        }
        if (time == null || !time.matches("([01][0-9]|2[0-3]):[0-5][0-9]")) {
            throw new InvalidInputException("Time must be in HH:mm format, e.g. 08:00.");
        }
        currentDay = day;
        currentTime = time;
        // Persist the clock so the GUI reopens with the same simulated time.
        files.saveSimulatedTime(day, time);
    }

    /**
     * Checks every patient for doses due at the simulated day and time, opens today's
     * compartment and returns the alarm text. Returns an empty string if nothing is due.
     * Doses that nobody takes are marked MISSED later by markMissedDoses().
     */
    public String getDueAlarmText() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < patientCount; i++) {
            Patient p = patients[i];
            schedule.rebuild(p);
            Medication[] due = schedule.checkDue(currentDay, currentTime);
            if (due.length > 0) {
                schedule.getCompartment(currentDay).openLid();
            }
            for (int d = 0; d < due.length; d++) {
                sb.append(buildAlarmText(p, due[d])).append("\n");
            }
        }
        return sb.toString().trim();
    }

    /** Builds the alarm text for one dose, depending on the patient's alarm mode. */
    public String buildAlarmText(Patient p, Medication m) {
        String mode = p.getAlarmMode();
        String signal;
        if (mode.equals("VIBRATE")) {
            signal = "~~~ VIBRATING ~~~";
        } else if (mode.equals("BOTH")) {
            signal = "*** ALARM (LOUD x3) *** ~~~ VIBRATING ~~~";
        } else {
            signal = "*** ALARM (LOUD x3) ***";
        }
        return "[PILL BOX - " + p.getName() + "] " + signal + "\n Time to take "
                + m.getName() + " " + m.getDose() + " (compartment " + currentDay + " open)";
    }

    /**
     * Returns the real calendar date (yyyy-MM-dd) of the simulated day in this week.
     * Example: if the simulated day is WED, this returns this week's Wednesday.
     * Use it as the date when you create a DoseLog, so logs match the simulated clock.
     */
    public String getSimulatedDate() {
        int index = 0;
        for (int i = 0; i < AlarmSchedule.DAYS.length; i++) {
            if (AlarmSchedule.DAYS[i].equals(currentDay)) {
                index = i;
            }
        }
        LocalDate monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return monday.plusDays(index).toString();
    }

    /** True if a log already exists for this patient, medicine, date and dose time. */
    private boolean hasLog(String patientId, String medName, String date, String time) {
        for (int i = 0; i < logCount; i++) {
            if (logs[i].getPatientId().equals(patientId)
                    && logs[i].getMedName().equals(medName)
                    && logs[i].getDate().equals(date)
                    && logs[i].getTime().equals(time)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Simulates "time passed and nobody opened the lid".
     * For every patient, each dose scheduled today at or before the simulated time
     * that has no log yet is recorded as MISSED, and the linked caregiver is alerted.
     * Returns text describing what happened (or "No missed doses.").
     */
    public String markMissedDoses() {
        StringBuilder sb = new StringBuilder();
        String date = getSimulatedDate();
        for (int i = 0; i < patientCount; i++) {
            Patient p = patients[i];
            schedule.rebuild(p);
            Compartment today = schedule.getCompartment(currentDay);
            for (int m = 0; m < today.getMedCount(); m++) {
                Medication med = today.getMedication(m);
                boolean timePassed = AlarmSchedule.isPastWindow(med.getTime(), AlarmSchedule.toMinutes(currentTime));
                if (timePassed && !hasLog(p.getId(), med.getName(), date, med.getTime())) {
                    addLog(new DoseLog(p.getId(), med.getName(), date, med.getTime(), "MISSED"));
                    // Persist immediately so the missed record survives an abnormal exit.
                    files.saveAll(this);
                    sb.append("MISSED: ").append(p.getName()).append(" did not take ")
                            .append(med.getName()).append(" (").append(med.getTime()).append(")\n");
                    Caregiver c = findCaregiver(p.getCaregiverId());
                    if (c != null) {
                        sb.append(alerts.missedDoseAlert(c, p, med,
                            getSimulatedDate() + " " + currentTime)).append("\n");
                    }
                }
            }
        }
        if (sb.length() == 0) {
            return "No missed doses.";
        }
        return sb.toString().trim();
    }

    // ---------- patient features ----------

    /** Returns the text of the medicines due today. */
    public String getScheduleText(Patient p) {
        schedule.rebuild(p);
        Compartment c = schedule.getCompartment(currentDay);
        StringBuilder sb = new StringBuilder();
        sb.append("Compartment ").append(currentDay).append(":\n");
        if (c.getMedCount() == 0) {
            sb.append("No medicine today.");
            return sb.toString();
        }
        for (int i = 0; i < c.getMedCount(); i++) {
            Medication m = c.getMedication(i);
            sb.append("- ").append(m.getTime()).append("  ").append(m.getName())
                    .append(" ").append(m.getDose())
                    .append("  (stock: ").append(m.getStock()).append(")\n");
            if (!m.getRemarks().isEmpty()) {
                sb.append("    Note: ").append(m.getRemarks()).append("\n");
            }
        }
        return sb.toString().trim();
    }

    /** Status recorded in the log for this patient's dose (TAKEN, SKIPPED,
     *  MISSED), or null when the dose has no record yet. */
    private String loggedStatus(String patientId, String medName, String date, String time) {
        for (int i = 0; i < logCount; i++) {
            DoseLog l = logs[i];
            if (l.getPatientId().equals(patientId)
                    && l.getMedName().equals(medName)
                    && l.getDate().equals(date)
                    && l.getTime().equals(time)) {
                return l.getStatus();
            }
        }
        return null;
    }

    /** Message used by confirmDose/skipDose when a dose was already processed:
     *  says WHICH status the dose already has, so TAKEN can never become
     *  SKIPPED (or vice versa) and the patient understands why. */
    private String alreadyProcessedMessage(String medName, String time, String existing) {
        return "The " + medName + " dose at " + time + " is already recorded as "
                + existing + " today and cannot be changed.";
    }

    /**
     * Records a dose as TAKEN, reduces stock and checks low stock.
     * Throws MedicationNotFoundException if the id is unknown, OutOfStockException
     * if the medicine is empty, and InvalidInputException if the dose is not
     * scheduled today, was already recorded, or is outside the confirmation window.
     */
    public String confirmDose(Patient p, String medId)
        throws MedicationNotFoundException, OutOfStockException, InvalidInputException {
            Medication med = p.findMedication(medId);
            if (med == null) {
                throw new MedicationNotFoundException("No medicine with id " + medId + ".");
            }
            if (!med.runsOn(currentDay)) {
                throw new InvalidInputException(med.getName() + " is not scheduled on " + currentDay + ".");
            }
            String date = getSimulatedDate();
            String existing = loggedStatus(p.getId(), med.getName(), date, med.getTime());
            if (existing != null) {
                throw new InvalidInputException(alreadyProcessedMessage(med.getName(), med.getTime(), existing));
            }
            if (!AlarmSchedule.isDueAt(med.getTime(), AlarmSchedule.toMinutes(currentTime))) {
                throw new InvalidInputException("The dose time " + med.getTime()
                        + " is not in the current confirmation window (now " + currentTime + ").");
            }
            if (med.getStock() == 0) {
                throw new OutOfStockException(med.getName() + " has no pills left.");
            }
            addLog(new DoseLog(p.getId(), med.getName(), date, med.getTime(), "TAKEN"));
            med.deductStock();

            // Persist immediately (log + reduced stock together): if the program
            // is closed or crashes without exiting via the start menu, the dose
            // record must still be on disk. Failures are reported by FileManager.
            files.saveAll(this);

            String result = "Dose confirmed: " + med.getName() + ". Stock left: " + med.getStock() + ".";
            if (med.isLowStock()) {
                Caregiver c = findCaregiver(p.getCaregiverId());
                if (c != null) {
                    result = result + "\n" + alerts.lowStockAlert(c, p, med,
                            getSimulatedDate() + " " + currentTime);
                }
            }
            return result;
        }

    /**
     * Records a dose as SKIPPED: the patient deliberately chose not to take it
     * (for example following a doctor's instruction). Unlike a TAKEN dose, no
     * pill is removed from stock. Uses the same guards as confirmDose(), so a
     * skipped dose is only recorded inside the same confirmation window and
     * counts in the weekly report's "Skipped" total.
     */
    public String skipDose(Patient p, String medId)
        throws MedicationNotFoundException, InvalidInputException {
            Medication med = p.findMedication(medId);
            if (med == null) {
                throw new MedicationNotFoundException("No medicine with id " + medId + ".");
            }
            if (!med.runsOn(currentDay)) {
                throw new InvalidInputException(med.getName() + " is not scheduled on " + currentDay + ".");
            }
            String date = getSimulatedDate();
            String existing = loggedStatus(p.getId(), med.getName(), date, med.getTime());
            if (existing != null) {
                throw new InvalidInputException(alreadyProcessedMessage(med.getName(), med.getTime(), existing));
            }
            if (!AlarmSchedule.isDueAt(med.getTime(), AlarmSchedule.toMinutes(currentTime))) {
                throw new InvalidInputException("The dose time " + med.getTime()
                        + " is not in the current confirmation window (now " + currentTime + ").");
            }
            addLog(new DoseLog(p.getId(), med.getName(), date, med.getTime(), "SKIPPED"));

            // Persist immediately: the skip record must survive an abnormal exit.
            files.saveAll(this);

            return "Dose skipped: " + med.getName() + " (not taken on purpose, no pill removed).";
        }

    /**
     * Returns the medicines currently due for one patient (inside the
     * confirmation window [dose time, dose time + 30 min) on the simulated
     * day). The GUI uses this to present a selectable list; dose confirmation
     * itself still goes through confirmDose(), which re-validates everything.
     */
    public Medication[] getDueMedications(Patient p) {
        schedule.rebuild(p);
        return schedule.checkDue(currentDay, currentTime);
    }

    /**
     * Returns the medicines scheduled for one patient on the current
     * simulated day (all dose times, not just the ones due now). Read-only;
     * the GUI uses it for the Medication Status list.
     */
    public Medication[] getTodayMedications(Patient p) {
        schedule.rebuild(p);
        Compartment c = schedule.getCompartment(currentDay);
        Medication[] result = new Medication[c.getMedCount()];
        for (int i = 0; i < c.getMedCount(); i++) {
            result[i] = c.getMedication(i);
        }
        return result;
    }

    /**
     * Status of ONE scheduled dose for the simulated day: "TAKEN", "SKIPPED"
     * or "MISSED" if a dose log exists for this patient/medicine/date/time;
     * otherwise "MISSED" when the confirmation window has passed without any
     * record, and "DUE" while the dose is still waiting (before or during
     * its window). Read-only - no records are created here; the missed log
     * itself is still only written by markMissedDoses().
     */
    public String getDoseStatus(Patient p, Medication m) {
        String date = getSimulatedDate();
        for (int i = 0; i < logCount; i++) {
            DoseLog l = logs[i];
            if (l.getPatientId().equals(p.getId())
                    && l.getMedName().equals(m.getName())
                    && l.getDate().equals(date)
                    && l.getTime().equals(m.getTime())) {
                return l.getStatus();
            }
        }
        if (AlarmSchedule.isPastWindow(m.getTime(), AlarmSchedule.toMinutes(currentTime))) {
            return "MISSED";
        }
        return "DUE";
    }

    /** Returns this patient's dose history as text. */
    public String getHistoryText(Patient p) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < logCount; i++) {
            if (logs[i].getPatientId().equals(p.getId())) {
                sb.append(logs[i]).append("\n");
            }
        }
        if (sb.length() == 0) {
            return "No dose history yet.";
        }
        return sb.toString().trim();
    }

    /**
     * Asks the AI for habit tips. If the AI is unavailable, catches AIServiceException
     * and returns a fallback message instead, so the program keeps working.
     */
    public String getHabitTipsText(Patient p) {
        int taken = countStatus(p.getId(), "TAKEN");
        int missed = countStatus(p.getId(), "MISSED");
        String prompt = "A patient took " + taken + " doses and missed " + missed
                + " doses recently. Give 3 short, friendly habit tips to help remember"
                + " medicine. Do not suggest doses or changing medicine. Use plain text.";
        String text;
        try {
            String reply = ai.ask(prompt);
            ai.logReply(p.getId(), prompt, reply);
            text = "AI coach:\n" + reply;
        } catch (AIServiceException e) {
            text = "AI coach is unavailable (" + e.getMessage() + ").\n"
                    + "Tip: keep your pill box next to something you use daily.";
        }
        return text + "\n(General tips only. Ask your doctor or pharmacist for medical advice.)";
    }

    /** Simulated emergency: alerts the linked caregiver. Returns the alert text. */
    public String pressEmergency(Patient p) throws InvalidInputException {
        Caregiver c = findCaregiver(p.getCaregiverId());
        if (c == null) {
            throw new InvalidInputException("No caregiver linked to this patient.");
        }
        return alerts.sendAlert(c, "EMERGENCY: " + p.getName() + " pressed the emergency button.",
                getSimulatedDate() + " " + currentTime);
    }

    // ---------- caregiver features ----------

    /**
     * Creates a patient, links it to this caregiver (and the caregiver to the patient).
     * Throws InvalidInputException if the id, name, password or alarm mode is invalid,
     * the id is already used, or a limit is reached.
     */
    public String registerPatient(Caregiver c, String id, String name, String password,
                                  String alarmMode) throws InvalidInputException {

        if (!InputHelper.isValidId(id)) {
            throw new InvalidInputException("Id must be 3-10 letters/digits, e.g. P002.");
        }
        if (!InputHelper.isValidName(name)) {
            throw new InvalidInputException("Name cannot be empty and must not contain '|'.");
        }
        if (!InputHelper.isValidPassword(password)) {
            throw new InvalidInputException("Password must be at least 4 characters and must not contain '|'.");
        }
        if (!alarmMode.equals("LOUD") && !alarmMode.equals("VIBRATE") && !alarmMode.equals("BOTH")) {
            throw new InvalidInputException("Alarm mode must be LOUD, VIBRATE or BOTH.");
        }
        if (findPatient(id) != null || findCaregiver(id) != null) {
            throw new InvalidInputException("Id " + id + " is already used.");
        }
        if (c.getPatientCount() >= Caregiver.MAX_PATIENTS) {
            throw new InvalidInputException("You already look after the maximum number of patients.");
        }
        Patient p = new Patient(id, name, password, alarmMode);
        if (!addPatient(p)) {
            throw new InvalidInputException("The system is full, cannot add more patients.");
        }
        c.addPatientId(id);
        p.setCaregiverId(c.getId());
        // Persist immediately: the registration must survive an abnormal exit.
        files.saveAll(this);
        return "Patient " + name + " (" + id + ") registered and linked to you.";
    }


    /**
     * Adds a medicine for one of the caregiver's patients.
     * Throws InvalidInputException if the patient is not linked, any field is
     * empty or contains '|', the time or days format is wrong, the medicine id
     * is already used for this patient, the stock is negative, or the list is full.
     */
    public String addMedicine(Caregiver c, String patientId, String medId, String name,
                              String dose, String time, String days, int stock,
                              String remarks) throws InvalidInputException {
        Patient p = findPatient(patientId);
        if (p == null || !c.looksAfter(patientId)) {
            throw new InvalidInputException("Invalid patient.");
        }
        if (medId.isEmpty() || name.isEmpty() || dose.isEmpty()
                || medId.contains("|") || name.contains("|") || dose.contains("|")) {
            throw new InvalidInputException("Fields cannot be empty or contain '|'.");
        }
        if (!time.matches("([01][0-9]|2[0-3]):[0-5][0-9]")) {
            throw new InvalidInputException("Time must be HH:mm.");
        }
        if (!days.equals("DAILY") && !days.matches("(MON|TUE|WED|THU|FRI|SAT|SUN)(,(MON|TUE|WED|THU|FRI|SAT|SUN))*")) {
            throw new InvalidInputException("Days must be DAILY or like MON,WED.");
        }
        if (p.findMedication(medId) != null) {
            throw new InvalidInputException("Medicine id " + medId + " is already used for this patient.");
        }
        if (findMedicationGlobal(medId, patientId) != null) {
            throw new InvalidInputException("Medicine id " + medId + " is already used by another patient. Use a different id.");
        }
        if (stock < 0) {
            throw new InvalidInputException("Stock cannot be negative.");
        }

        Medication m = new Medication(medId, patientId, name, dose, time, days, stock, remarks.replace("|", " "));
        if (!p.addMedication(m)) {
            throw new InvalidInputException("Medicine list is full.");
        }
        // Persist immediately: the new medicine must survive an abnormal exit.
        files.saveAll(this);
        return "Added " + name + " for " + p.getName() + ".";
    }

    /**
     * Next free medicine id (M001, M002, ...) scanning ALL patients' medicine
     * lists for gaps, so ids are globally unique even after records were
     * removed or skipped. Returns null in the (practically impossible) case
     * that no id below M999 is free. Uniqueness is still re-validated by
     * addMedicine before any record is stored.
     */
    public String nextMedicineId() {
        for (int n = 1; n <= 999; n++) {
            String candidate = String.format("M%03d", n);
            if (findMedicationGlobal(candidate, null) == null) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * Restocks a medicine belonging to one of the caregiver's patients:
     * adds the (positive) quantity to the CURRENT stock of the existing
     * record (no duplicate medicine is created), persists immediately,
     * and returns a result message. The low-stock status is simply
     * re-evaluated from the new stock by the existing Medication rules
     * (isLowStock) wherever it is displayed.
     * Throws InvalidInputException for a bad patient/medicine id, a
     * medicine not owned by the caregiver's patient, or a non-positive
     * quantity. Capacity limits (999 pills) keep the value realistic.
     */
    public String restockMedicine(Caregiver c, String patientId, String medId, int quantity)
            throws InvalidInputException, MedicationNotFoundException {
        Patient p = findPatient(patientId);
        if (p == null || !c.looksAfter(patientId)) {
            throw new InvalidInputException("Invalid patient.");
        }
        Medication med = p.findMedication(medId);
        if (med == null) {
            throw new MedicationNotFoundException("No medicine with id " + medId
                    + " for patient " + patientId + ".");
        }
        if (quantity <= 0) {
            throw new InvalidInputException("Restock quantity must be a positive whole number.");
        }
        int newStock = med.getStock() + quantity;
        if (newStock > 999) {
            throw new InvalidInputException("Stock cannot exceed 999 pills (current "
                    + med.getStock() + " + " + quantity + ").");
        }
        med.setStock(newStock);

        // Persist immediately: the restocked value must survive an abnormal exit.
        files.saveAll(this);

        String result = "Restocked " + med.getName() + " for " + p.getName()
                + ". New stock: " + newStock + " pills.";
        if (med.isLowStock()) {
            result += " (Still low stock: fewer than " + Medication.LOW_STOCK_LIMIT + " left.)";
        }
        return result;
    }

    /** Returns stock for every medicine of the caregiver's patients. */
    public String getStockText(Caregiver c) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < c.getPatientCount(); i++) {
            Patient p = findPatient(c.getPatientId(i));
            if (p == null) continue;
            sb.append("Patient ").append(p.getName()).append(":\n");
            for (int m = 0; m < p.getMedCount(); m++) {
                Medication med = p.getMedication(m);
                sb.append("  ").append(med.getName()).append(": ")
                        .append(med.getStock()).append(" left");
                if (med.isLowStock()) {
                    sb.append("  <-- LOW STOCK");
                }
                sb.append("\n");
            }
        }
        if (sb.length() == 0) {
            return "No patients or medicines yet.";
        }
        return sb.toString().trim();
    }

    /**
     * Returns the alerts saved for this caregiver.
     */
    public String getAlertsText(Caregiver c) {
        File file = new File("logs/caregiver_alerts.txt");
        if (!file.exists()) {
            return "No alerts yet.";
        }

        String text = "";
        try (Scanner sc = new Scanner(file)) {
            while (sc.hasNextLine()) {
                String[] p = sc.nextLine().split("\\|", -1);
                if (p.length >= 3 && p[1].equals(c.getId())) {
                    text += p[0] + "  " + p[2] + "\n";
                }
            }
        } catch (IOException e) {
            return "Could not read alerts.";
        }

        return text.isEmpty() ? "No alerts yet." : text.trim();
    }

    /** Returns the dose log of every patient this caregiver looks after. */
    public String getDoseLogText(Caregiver c) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < logCount; i++) {
            if (c.looksAfter(logs[i].getPatientId())) {
                sb.append(logs[i].getPatientId()).append("  ").append(logs[i]).append("\n");
            }
        }
        if (sb.length() == 0) {
            return "No dose log yet.";
        }
        return sb.toString().trim();
    }

    /**
     * Returns the weekly report text for one of this caregiver's patients.
     * Only dose logs from the current simulated week are counted.
     */
    public String getWeeklyReportText(Caregiver c, String patientId) throws InvalidInputException {
        Patient p = findPatient(patientId);
        if (p == null || !c.looksAfter(patientId)) {
            throw new InvalidInputException("Patient not found or not linked to you.");
        }

        int taken = countStatus(patientId, "TAKEN");
        int missed = countStatus(patientId, "MISSED");
        int skipped = countStatus(patientId, "SKIPPED");

        String aiTip = "";
        try {
            aiTip = ai.getWeeklyTip(patientId, taken, missed, skipped);
        } catch (AIServiceException e) {
            aiTip = "AI suggestion unavailable (" + e.getMessage() + "). Keep a consistent daily routine.";
        }
        
        String[] range = getWeekRange();
        String reportText = reports.generateWeeklyReport(p, logs, logCount, aiTip, range[0], range[1]);
        String filePath = reports.saveToFile(patientId, reportText);
        if (filePath == null) {
            return reportText + "\n\n[WARNING: could not save the report file - it was NOT written to disk.]";
        }
        return reportText + "\n\n[Saved to " + filePath + "]";
    }

    /**
     * Returns an AI summary of one patient's week.
     * Only dose logs from the current simulated week are counted.
     */
    public String getAISummaryText(Caregiver c, String patientId) throws InvalidInputException {
        Patient p = findPatient(patientId);
        if (p == null || !c.looksAfter(patientId)) {
            throw new InvalidInputException("Patient not found or not linked to you.");
        }

        int taken = countStatus(patientId, "TAKEN");
        int missed = countStatus(patientId, "MISSED");
        int skipped = countStatus(patientId, "SKIPPED");

        String prompt = "Patient " + p.getName() + " had " + taken + " taken, " + missed
                + " missed, and " + skipped + " skipped doses this week. "
                + "Give a short 2-sentence summary for their caregiver with a practical reminder tip. "
                + "Do not give medical dosage advice. Use plain text.";
        try {
            String reply = ai.ask(prompt);
            ai.logReply(patientId, prompt, reply);
            return "AI Weekly Summary (" + p.getName() + "):\n" + reply
                    + "\n(General guidance only. Consult a doctor or pharmacist for medical advice.)";
        } catch (AIServiceException e) {
            return "AI summary unavailable (" + e.getMessage() + ").\n"
                    + "Summary: " + p.getName() + " took " + taken + " doses and missed " + missed + " doses this week.";
        }
    }

    // ---------- helper ----------

    /**
     * Returns the Monday and Sunday dates ("yyyy-MM-dd") of the current simulated
     * week as a two-element array, so weekly counting can compare DoseLog dates
     * with plain string comparison (lexicographic = chronological for this format).
     */
    private String[] getWeekRange() {
        String monday = LocalDate.parse(getSimulatedDate())
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString();
        String sunday = LocalDate.parse(getSimulatedDate())
                .with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).toString();
        String[] range = new String[2];
        range[0] = monday;
        range[1] = sunday;
        return range;
    }

    /**
     * Finds a medicine with the given id under ANY patient (not just the given one).
     * Returns null if no other patient has this medicine id. Used by addMedicine()
     * to keep medicine ids globally unique, so a medId in dose logs and the GUI
     * always identifies exactly one (patient, medicine) pair.
     */
    private Medication findMedicationGlobal(String medId, String excludePatientId) {
        for (int i = 0; i < patientCount; i++) {
            Patient p = patients[i];
            if (p.getId().equals(excludePatientId)) continue;
            for (int m = 0; m < p.getMedCount(); m++) {
                if (p.getMedication(m).getId().equals(medId)) {
                    return p.getMedication(m);
                }
            }
        }
        return null;
    }

    /** Counts a patient's DoseLog records with the given status, for the current simulated week only. */
    private int countStatus(String patientId, String status) {
        String[] range = getWeekRange();
        int count = 0;
        for (int i = 0; i < logCount; i++) {
            String d = logs[i].getDate();
            if (d.compareTo(range[0]) >= 0 && d.compareTo(range[1]) <= 0
                    && logs[i].getPatientId().equals(patientId) && logs[i].getStatus().equals(status)) {
                count++;
            }
        }
        return count;
    }
}
