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
    /** AI Visual Health Observation records (arrays + counter, no Collections). */
    private HealthImageRecord[] healthImages = new HealthImageRecord[HealthImageRecord.MAX_RECORDS];
    private int healthImageCount = 0;
    /** AI Traditional Chinese Medicine Assistant records (plain array + counter, no Collections). */
    private TCMAssessment[] tcmAssessments = new TCMAssessment[TCMAssessment.MAX_ASSESSMENTS];
    private int tcmAssessmentCount = 0;

    private String currentDay = "MON";     // simulated day
    private String currentTime = "08:00";  // simulated time

    private AlarmSchedule schedule = new AlarmSchedule();
    private AlertManager alerts = new AlertManager();
    private FileManager files = new FileManager();
    private TCMFileManager tcmFiles = new TCMFileManager();
    private ReportGenerator reports = new ReportGenerator();
    private AIHelper ai = new AIHelper();

    /** Read-only access to the shared AIHelper for modular AI services. */
    public AIHelper getAIHelper() { return ai; }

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
        if (d == null) return false;
        if (logCount >= logs.length) {
            DoseLog[] grown = new DoseLog[logs.length * 2];
            System.arraycopy(logs, 0, grown, 0, logCount);
            logs = grown;
        }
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

    /** Storage helpers for AI Visual Health Observation records. */
    public boolean addHealthImage(HealthImageRecord r) {
        if (healthImageCount >= healthImages.length) return false;
        healthImages[healthImageCount] = r;
        healthImageCount++;
        return true;
    }

    public HealthImageRecord getHealthImage(int index) { return healthImages[index]; }
    public int getHealthImageCount() { return healthImageCount; }

    /** Next free record id: H0001, H0002, ... scanning for gaps, so ids
     *  stay unique even if a record file line was removed. */
    public String nextHealthImageId() {
        for (int n = 1; n <= 9999; n++) {
            String candidate = String.format("H%04d", n);
            if (findHealthImage(candidate) == null) {
                return candidate;
            }
        }
        return null;
    }

    public HealthImageRecord findHealthImage(String recordId) {
        for (int i = 0; i < healthImageCount; i++) {
            if (healthImages[i].getRecordId().equals(recordId)) {
                return healthImages[i];

            }
        }
        return null;
    }

    /**
     * CAREGIVER-ONLY: stores a new health image record, enforcing the
     * workflow where only caregivers upload images. The caregiver must not
     * be null (a patient session cannot call this) and must own the patient
     * the record belongs to (looksAfter). Returns an error message on
     * rejection, or null on success. The primitive addHealthImage() stays
     * for file loading.
     */
    public String saveHealthImageRecord(Caregiver c, HealthImageRecord record) {
        if (c == null) {
            return "Only caregivers can upload health images.";
        }
        if (record == null) {
            return "Health image record is missing.";
        }
        if (!c.looksAfter(record.getPatientId())) {
            return "This patient is not linked to you, so you cannot upload images for them.";
        }
        if (findHealthImage(record.getRecordId()) != null) {
            return "Record id " + record.getRecordId() + " is already used.";
        }
        if (!addHealthImage(record)) {
            return "The record list is full (max " + HealthImageRecord.MAX_RECORDS + ").";
        }
        return null;   // success
    }

    /**
     * Returns one patient's health image records as an array (newest first),
     * for the observation history. OWNERSHIP is revalidated here, not just in
     * the GUI: caregiver access requires c.looksAfter(patientId); a patient
     * asking for their own records passes their own id with a null caregiver.
     * Returns an empty array (never null) when there is no history or no
     * authorisation. Plain array + counter style, no Collections.
     */
    public HealthImageRecord[] getHealthImagesFor(Caregiver c, String patientId) {
        if (c != null && !c.looksAfter(patientId)) {
            return new HealthImageRecord[0];
        }
        int count = 0;
        for (int i = 0; i < healthImageCount; i++) {
            if (healthImages[i].getPatientId().equals(patientId)) {
                count++;
            }
        }
        HealthImageRecord[] result = new HealthImageRecord[count];
        int index = 0;
        for (int i = healthImageCount - 1; i >= 0; i--) {
            if (healthImages[i].getPatientId().equals(patientId)) {
                result[index] = healthImages[i];
                index++;
            }
        }
        return result;
    }

    /**
     * Runs the AI Visual Health Observation for one stored record, on behalf
     * of a CAREGIVER (ownership is checked: the caregiver must be linked to
     * the record's patient): reads the
     * saved image, sends it (Base64 data URL) with the category and notes to
     * the vision model via AIHelper.askImage(), stores the reply as the
     * record's observation, and persists immediately.
     * On ANY failure the record and its image are left exactly as they were
     * (the observation simply stays empty); the AIServiceException message
     * is wrapped in an InvalidInputException for the GUI to display.
     */
    public String observeHealthImage(Caregiver c, String recordId)
            throws InvalidInputException, AIServiceException {
        // CAREGIVER-ONLY + ownership: AI analysis is requested by the
        // caregiver; a null caregiver (patient session) is rejected, and the
        // caregiver must own the patient whose record is being analysed.
        if (c == null) {
            throw new InvalidInputException("Only caregivers can request AI visual observations.");
        }
        HealthImageRecord record = findHealthImage(recordId);
        if (record == null) {
            throw new InvalidInputException("No health image record with id " + recordId + ".");
        }
        if (!c.looksAfter(record.getPatientId())) {
            throw new InvalidInputException(
                    "This patient is not linked to you, so you cannot analyse their images.");
        }
        File imageFile = new File(record.getImagePath());
        if (!imageFile.exists() || !imageFile.isFile()) {
            throw new InvalidInputException("The saved image file is missing ("
                    + record.getImagePath() + ").");
        }
        // Read + Base64-encode the stored image.
        byte[] bytes;
        try {
            bytes = java.nio.file.Files.readAllBytes(imageFile.toPath());
        } catch (IOException e) {
            throw new InvalidInputException("Could not read the saved image file.");
        }
        String mimeType = record.getImagePath().toLowerCase().endsWith(".png")
                ? "image/png" : "image/jpeg";
        String base64 = java.util.Base64.getEncoder().encodeToString(bytes);

        // Safety prompt: visible characteristics ONLY, never a diagnosis.
        String prompt = buildObservationPrompt(record.getCategory(), record.getNotes());

        // Network call (run on a background worker by the GUI).
        String observation = ai.askImage(prompt, base64, mimeType);
        ai.logReply(record.getPatientId(), prompt, observation);

        // Success only from here: update the EXISTING record, no duplicate.
        record.setObservation(observation);
        files.saveAll(this);
        return observation;
    }

    /** Builds the safety-first observation prompt for one category. */
    private String buildObservationPrompt(String category, String notes) {
        String focus;
        if (category.equals("FACE")) {
            focus = "the apparent skin colour of the face and visible surface appearance "
                    + "(for example whether the skin looks even, dry or oily)";
        } else if (category.equals("TONGUE")) {
            focus = "the visible colour of the tongue, any coating, and surface texture";
        } else if (category.equals("HANDS")) {
            focus = "the visible skin appearance of the hands (texture, moisture, visible marks)";
        } else if (category.equals("FINGERNAILS")) {
            focus = "the visible colour of the nails and their surface characteristics "
                    + "(shape, ridges, smoothness)";
        } else {
            focus = "the visible surface characteristics of the photographed area";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("You are looking at a photograph of a patient's ").append(category.toLowerCase())
                .append(" uploaded to a medication reminder app for general wellness tracking. ")
                .append("Describe ").append(focus).append(". ");
        if (notes != null && !notes.isEmpty() && !notes.equals("-")) {
            sb.append("The patient added these notes: \"").append(notes)
                    .append("\". Take the notes into account only as context. ");
        }
        sb.append("\n\nSTRICT RULES you must follow:\n")
                .append("1. Describe only VISIBLE characteristics in the photo. Do NOT diagnose "
                        + "any disease or condition. Never claim that pallor proves anaemia, or "
                        + "that nail appearance proves a nutritional deficiency, or anything similar.\n")
                .append("2. Do NOT infer or mention ethnicity, identity, age or any personal "
                        + "characteristics of the person.\n")
                .append("3. Explain that lighting, camera quality and image conditions can "
                        + "affect what is visible, so the observations may not be accurate.\n")
                .append("4. Do NOT give false reassurance. If something looks unusual or "
                        + "changed, say so neutrally and recommend professional medical "
                        + "assessment by a doctor.\n")
                .append("5. Structure the answer in two short sections, clearly separated: "
                        + "'Visible observations:' then 'Limitations and advice:'. Plain text only.");
        return sb.toString();
    }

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
        tcmAssessmentCount = tcmFiles.loadAssessments(tcmAssessments);
        String[] savedTime = files.loadSimulatedTime();
        if (savedTime != null) {
            // Trust only valid saved values; otherwise keep the MON 08:00 default.
            boolean validDay = false;
            for (int i = 0; i < AlarmSchedule.DAYS.length; i++) {
                if (AlarmSchedule.DAYS[i].equals(savedTime[0])) {
                    validDay = true;
                }
            }
            boolean validTime = savedTime[1] != null && savedTime[1].matches("([01][0-9]|2[0-3]):[0-5][0-9]");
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
        tcmFiles.saveAssessments(tcmAssessments, tcmAssessmentCount);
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
        for (int i = 0; i < healthImageCount; i++) {
            healthImages[i] = null;
        }
        healthImageCount = 0;
        for (int i = 0; i < tcmAssessmentCount; i++) {
            tcmAssessments[i] = null;
        }
        tcmAssessmentCount = 0;
        // 2. Reset the simulated clock.
        currentDay = "MON";
        currentTime = "08:00";
        // 3. Clear the data files (and the settings + alert logs), keeping the files.
        files.resetAllData();
        tcmFiles.resetAllTCMData();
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
        if (login == null || login.isEmpty()) {
            return null;
        }
        Patient p = findPatient(login);
        if (p != null) {
            return p;
        }
        Caregiver c = findCaregiver(login);
        if (c != null) {
            return c;
        }
        for (int i = 0; i < patientCount; i++) {
            if (patients[i].matchesLogin(login)) {
                return patients[i];
            }
        }
        for (int i = 0; i < caregiverCount; i++) {
            if (caregivers[i].matchesLogin(login)) {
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
        return "[PILL BOX - " + p.getName() + "] " + signal + "\nTime to take " + m.getName() + " " + m.getDose() + " (compartment " + currentDay + " open)\n";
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
            if (logs[i].getPatientId().equals(patientId) && logs[i].getMedName().equals(medName) && logs[i].getDate().equals(date) && logs[i].getTime().equals(time)) {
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

    /** Status recorded in the log for this patient's dose (TAKEN, SKIPPED, MISSED), or null when the dose has no record yet. */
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
                throw new InvalidInputException("The dose time " + med.getTime() + " is not in the current confirmation window (now " + currentTime + ").");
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
                throw new InvalidInputException("The dose time " + med.getTime() + " is not in the current confirmation window (now " + currentTime + ").");
            }
            addLog(new DoseLog(p.getId(), med.getName(), date, med.getTime(), "SKIPPED"));

            // Persist immediately: the skip record must survive an abnormal exit.
            files.saveAll(this);

            return "Dose skipped: " + med.getName() + " (not taken on purpose, no pill removed).";
        }

    /**
     * Records a single scheduled dose as MISSED on the current simulated day,
     * persists immediately, and sends a simulated missed-dose alert to the
     * linked caregiver (if any). Does not deduct stock.
     */
    public String markDoseMissed(Patient p, String medId)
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
        addLog(new DoseLog(p.getId(), med.getName(), date, med.getTime(), "MISSED"));
        files.saveAll(this);

        String result = "Dose recorded as MISSED: " + med.getName() + " (" + med.getTime() + ").";
        Caregiver c = findCaregiver(p.getCaregiverId());
        if (c != null) {
            result = result + "\n" + alerts.missedDoseAlert(c, p, med,
                    date + " " + currentTime);
        }
        return result;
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
        if (p == null || c == null || !c.looksAfter(patientId)) {
            throw new InvalidInputException("Invalid patient.");
        }
        if (medId == null || name == null || dose == null || time == null || days == null
                || medId.isEmpty() || name.isEmpty() || dose.isEmpty()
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
        if (stock > 999) {
            throw new InvalidInputException("Stock cannot exceed 999 pills.");
        }

        String safeRemarks = (remarks == null) ? "" : remarks.replace("|", " ");
        Medication m = new Medication(medId, patientId, name, dose, time, days, stock, safeRemarks);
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
            throw new MedicationNotFoundException("No medicine with id " + medId + " for patient " + patientId + ".");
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

    // ---------- Caregiver selected-patient isolated queries (plain arrays, no Collections) ----------

    /** Returns all Patient accounts linked to this caregiver (never unlinked patients). */
    public Patient[] getLinkedPatients(Caregiver c) {
        if (c == null) {
            return new Patient[0];
        }
        int validCount = 0;
        for (int i = 0; i < c.getPatientCount(); i++) {
            if (findPatient(c.getPatientId(i)) != null) {
                validCount++;
            }
        }
        Patient[] result = new Patient[validCount];
        int idx = 0;
        for (int i = 0; i < c.getPatientCount(); i++) {
            Patient p = findPatient(c.getPatientId(i));
            if (p != null) {
                result[idx++] = p;
            }
        }
        return result;
    }

    /**
     * Validates the caregiver-patient link before returning a Patient.
     * Returns null if the caregiver is null or does not look after patientId.
     */
    public Patient getAuthorisedPatient(Caregiver c, String patientId) {
        if (c == null || patientId == null || patientId.isEmpty() || !c.looksAfter(patientId)) {
            return null;
        }
        return findPatient(patientId);
    }

    /** Returns ONLY the selected linked patient's medications (empty if unauthorised). */
    public Medication[] getMedicationsFor(Caregiver c, String patientId) {
        Patient p = getAuthorisedPatient(c, patientId);
        if (p == null) {
            return new Medication[0];
        }
        Medication[] meds = new Medication[p.getMedCount()];
        for (int i = 0; i < p.getMedCount(); i++) {
            meds[i] = p.getMedication(i);
        }
        return meds;
    }

    /** Returns ONLY the selected linked patient's dose logs, newest first (empty if unauthorised). */
    public DoseLog[] getDoseLogsFor(Caregiver c, String patientId) {
        Patient p = getAuthorisedPatient(c, patientId);
        if (p == null) {
            return new DoseLog[0];
        }
        int count = 0;
        for (int i = 0; i < logCount; i++) {
            if (logs[i].getPatientId().equals(p.getId())) {
                count++;
            }
        }
        DoseLog[] out = new DoseLog[count];
        int idx = 0;
        for (int i = logCount - 1; i >= 0; i--) {
            if (logs[i].getPatientId().equals(p.getId())) {
                out[idx++] = logs[i];
            }
        }
        return out;
    }

    /**
     * Returns {taken, skipped, missed} counts for ONLY the selected linked patient.
     * Returns {0, 0, 0} if unauthorised.
     */
    public int[] getAdherenceSummaryFor(Caregiver c, String patientId) {
        int[] stats = new int[]{0, 0, 0};
        Patient p = getAuthorisedPatient(c, patientId);
        if (p == null) {
            return stats;
        }
        for (int i = 0; i < logCount; i++) {
            if (logs[i].getPatientId().equals(p.getId())) {
                String st = logs[i].getStatus();
                if ("TAKEN".equalsIgnoreCase(st)) stats[0]++;
                else if ("SKIPPED".equalsIgnoreCase(st)) stats[1]++;
                else if ("MISSED".equalsIgnoreCase(st)) stats[2]++;
            }
        }
        return stats;
    }

    /**
     * Returns saved alerts for ONLY the selected linked patient (newest first)
     * as rows of {timestamp, patientLabel, message}.
     * Enforces caregiver ownership via getAuthorisedPatient before reading.
     */
    public String[][] getAlertsFor(Caregiver c, String patientId) {
        Patient selected = getAuthorisedPatient(c, patientId);
        if (selected == null) {
            return new String[0][0];
        }
        File file = new File(AlertManager.ALERT_FILE);
        if (!file.exists()) {
            return new String[0][0];
        }
        // Grow plain 2D array dynamically if needed (zero Java Collections)
        String[][] temp = new String[64][3];
        int count = 0;
        String targetLabel = selected.getId() + " - " + selected.getName();
        try (Scanner sc = new Scanner(file)) {
            while (sc.hasNextLine()) {
                String[] parts = sc.nextLine().split("\\|", -1);
                if (parts.length < 3 || !parts[1].equals(c.getId())) {
                    continue;
                }
                if (alertMatchesPatient(parts[2], selected)) {
                    if (count >= temp.length) {
                        String[][] grown = new String[temp.length * 2][3];
                        System.arraycopy(temp, 0, grown, 0, count);
                        temp = grown;
                    }
                    temp[count][0] = parts[0];
                    temp[count][1] = targetLabel;
                    temp[count][2] = parts[2];
                    count++;
                }
            }
        } catch (IOException e) {
            return new String[0][0];
        }
        // Return newest first
        String[][] out = new String[count][3];
        for (int i = 0; i < count; i++) {
            out[i] = temp[count - 1 - i];
        }
        return out;
    }

    /** Checks whether a stored alert message belongs to the specified linked patient. */
    public static boolean alertMatchesPatient(String message, Patient p) {
        if (message == null || message.isEmpty() || p == null) {
            return false;
        }
        String trimmed = message.trim();
        if (trimmed.startsWith("EMERGENCY: ")) {
            trimmed = trimmed.substring("EMERGENCY: ".length()).trim();
        } else if (trimmed.startsWith("Low stock: ")) {
            trimmed = trimmed.substring("Low stock: ".length()).trim();
        }
        String pname = p.getName();
        if (pname != null && !pname.isEmpty()) {
            String lowerMsg = trimmed.toLowerCase();
            String lowerName = pname.toLowerCase();
            if (lowerMsg.equals(lowerName) || lowerMsg.startsWith(lowerName + " ")
                    || lowerMsg.startsWith(lowerName + ".") || lowerMsg.startsWith(lowerName + ",")) {
                return true;
            }
        }
        return message.contains(p.getId());
    }

    // ---------- AI Traditional Chinese Medicine Assistant (privacy-enforced) ----------

    /** Returns the next gap-safe TCM assessment ID (TCM0001..TCM9999). */
    public String nextTCMAssessmentId() {
        for (int n = 1; n <= 9999; n++) {
            String candidate = String.format("TCM%04d", n);
            if (findTCMAssessment(candidate) == null) {
                return candidate;
            }
        }
        return null;
    }

    /** Finds a saved TCM assessment by its ID, or returns null. */
    public TCMAssessment findTCMAssessment(String assessmentId) {
        if (assessmentId == null) {
            return null;
        }
        for (int i = 0; i < tcmAssessmentCount; i++) {
            if (tcmAssessments[i].getAssessmentId().equals(assessmentId)) {
                return tcmAssessments[i];
            }
        }
        return null;
    }

    /**
     * Creates and persists a TCM assessment for the logged-in patient.
     * Ownership is strictly bound to the authenticated Patient object, and any
     * retained photograph is stored privately under data/tcm_assessments/images/.
     * Never modifies any medication, stock, or dose schedule.
     */
    public TCMAssessment createAndSaveTCMAssessment(Patient patient,
                                                    TCMAssessmentResult result,
                                                    String dateTime,
                                                    String patientInput,
                                                    TCMImageRecord imageToSave)
            throws InvalidInputException, InvalidTCMImageException {
        if (patient == null) {
            throw new InvalidInputException("Only a logged-in patient can save a TCM assessment.");
        }
        if (result == null) {
            throw new InvalidInputException("Assessment result is missing.");
        }
        if (tcmAssessmentCount >= tcmAssessments.length) {
            throw new InvalidInputException("Assessment history is full (max "
                    + TCMAssessment.MAX_ASSESSMENTS + "). Please delete older records first.");
        }
        String assessmentId = nextTCMAssessmentId();
        if (assessmentId == null) {
            throw new InvalidInputException("No free TCM assessment IDs remain.");
        }
        String storedImagePath = "-";
        if (imageToSave != null && result.getAssessmentType().isImageBased()) {
            storedImagePath = tcmFiles.saveAssessmentImage(
                    imageToSave, assessmentId, patient.getId(), result.getAssessmentType());
        }
        TCMAssessment record = new TCMAssessment(
                assessmentId,
                patient.getId(),
                result.getAssessmentType(),
                dateTime,
                storedImagePath,
                patientInput,
                result);
        tcmAssessments[tcmAssessmentCount] = record;
        tcmAssessmentCount++;
        tcmFiles.saveAssessments(tcmAssessments, tcmAssessmentCount);
        return record;
    }

    /**
     * Returns saved TCM assessments for patientId (newest first) ONLY if the
     * requester is authorised:
     *   - Patient: must match patientId (strict self-only access)
     *   - Caregiver: must satisfy caregiver.looksAfter(patientId)
     * Unauthorised callers always receive an empty array (never another patient's data).
     */
    public TCMAssessment[] getTCMAssessmentsFor(User requester, String patientId) {
        if (requester == null || patientId == null || patientId.isEmpty()) {
            return new TCMAssessment[0];
        }
        boolean authorised = false;
        if (requester instanceof Patient) {
            authorised = requester.getId().equals(patientId);
        } else if (requester instanceof Caregiver) {
            authorised = ((Caregiver) requester).looksAfter(patientId);
        }
        if (!authorised) {
            return new TCMAssessment[0];
        }

        int count = 0;
        for (int i = 0; i < tcmAssessmentCount; i++) {
            if (tcmAssessments[i].getPatientId().equals(patientId)) {
                count++;
            }
        }
        TCMAssessment[] out = new TCMAssessment[count];
        int idx = 0;
        for (int i = tcmAssessmentCount - 1; i >= 0; i--) {
            if (tcmAssessments[i].getPatientId().equals(patientId)) {
                out[idx++] = tcmAssessments[i];
            }
        }
        return out;
    }

    /** Returns authorised TCM assessments filtered to one assessment type (newest first). */
    public TCMAssessment[] getTCMAssessmentsByType(User requester,
                                                   String patientId,
                                                   TCMAssessmentType type) {
        TCMAssessment[] all = getTCMAssessmentsFor(requester, patientId);
        if (type == null) {
            return all;
        }
        int count = 0;
        for (int i = 0; i < all.length; i++) {
            if (all[i].getAssessmentType() == type) {
                count++;
            }
        }
        TCMAssessment[] filtered = new TCMAssessment[count];
        int idx = 0;
        for (int i = 0; i < all.length; i++) {
            if (all[i].getAssessmentType() == type) {
                filtered[idx++] = all[i];
            }
        }
        return filtered;
    }

    /**
     * Deletes one TCM assessment record and its stored image file (if any).
     * Strictly restricted to the owning patient; throws InvalidInputException otherwise.
     */
    public void deleteTCMAssessment(Patient requester, String assessmentId)
            throws InvalidInputException {
        if (requester == null) {
            throw new InvalidInputException("Only the patient who owns this record can delete it.");
        }
        int foundIndex = -1;
        for (int i = 0; i < tcmAssessmentCount; i++) {
            if (tcmAssessments[i].getAssessmentId().equals(assessmentId)) {
                foundIndex = i;
                break;
            }
        }
        if (foundIndex < 0) {
            throw new InvalidInputException("Assessment " + assessmentId + " was not found.");
        }
        TCMAssessment target = tcmAssessments[foundIndex];
        if (!target.getPatientId().equals(requester.getId())) {
            throw new InvalidInputException("Access denied: you can only delete your own assessments.");
        }
        tcmFiles.deleteStoredImage(target.getImagePath());
        for (int i = foundIndex; i < tcmAssessmentCount - 1; i++) {
            tcmAssessments[i] = tcmAssessments[i + 1];
        }
        tcmAssessments[tcmAssessmentCount - 1] = null;
        tcmAssessmentCount--;
        tcmFiles.saveAssessments(tcmAssessments, tcmAssessmentCount);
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
