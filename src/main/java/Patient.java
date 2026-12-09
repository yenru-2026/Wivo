/**
 * A patient who uses the pill box.
 * Owner: Member 2 (Users and menus).
 * Stores the patient's medicines in a plain array with its own counter.
 * showMenu() is a temporary console menu: it asks questions and prints what
 * PillBoxController returns. The GUI replaces it later.
 */
public class Patient extends User {

    public static final int MAX_MEDS = 20;

    private String alarmMode;          // LOUD, VIBRATE or BOTH
    private String caregiverId;        // id of the linked caregiver, or "-" if none
    private Medication[] meds = new Medication[MAX_MEDS];
    private int medCount = 0;

    /** Creates a patient with an alarm mode (LOUD, VIBRATE or BOTH). */
    public Patient(String id, String name, String password, String alarmMode) {
        super(id, name, password);
        this.alarmMode = alarmMode;
        this.caregiverId = "-";
    }

    @Override
    public String getRole() { return "PATIENT"; }

    public String getAlarmMode() { return alarmMode; }

    /** Sets the alarm mode only if it is one of the three valid values. */
    public void setAlarmMode(String mode) {
        if ("LOUD".equals(mode) || "VIBRATE".equals(mode) || "BOTH".equals(mode)) {
            this.alarmMode = mode;
        }
    }

    public String getCaregiverId() { return caregiverId; }

    public void setCaregiverId(String caregiverId) { this.caregiverId = caregiverId; }

    /** Adds a medicine to the array. Returns false if the array is full. */
    public boolean addMedication(Medication m) {
        if (medCount >= MAX_MEDS) {
            return false;
        }
        meds[medCount] = m;
        medCount++;
        return true;
    }

    public Medication getMedication(int index) { return meds[index]; }

    public int getMedCount() { return medCount; }

    /** Finds a medicine by id using a loop. Returns null if not found. */
    public Medication findMedication(String medId) {
        for (int i = 0; i < medCount; i++) {
            if (meds[i].getId().equals(medId)) {
                return meds[i];
            }
        }
        return null;
    }

    /** Console only: lets the patient choose LOUD, VIBRATE or BOTH. */
    public void changeAlarmMode() {
        System.out.println("1. LOUD   2. VIBRATE   3. BOTH");
        int c = InputHelper.readInt("Choose alarm mode: ", 1, 3);
        if (c == 1) setAlarmMode("LOUD");
        else if (c == 2) setAlarmMode("VIBRATE");
        else setAlarmMode("BOTH");
        System.out.println("Alarm mode set to " + alarmMode + ".");
    }

    /** Patient text menu (temporary, for testing the backend). */
    @Override
    public void showMenu(PillBoxController controller) {
        int choice;
        do {
            System.out.println("\n===== PILL BOX DISPLAY - PATIENT (" + name + ") =====");
            System.out.println("1. View today's schedule");
            System.out.println("2. Confirm dose taken");
            System.out.println("3. Check dose history");
            System.out.println("4. Get habit tips (AI)");
            System.out.println("5. Press emergency button");
            System.out.println("6. Change alarm mode");
            System.out.println("7. Skip dose (deliberately not taken)");
            System.out.println("0. Logout");
            choice = InputHelper.readInt("Choose: ", 0, 7);
            try {
                switch (choice) {
                    case 1:
                        System.out.println(controller.getScheduleText(this));
                        break;
                    case 2:
                        String medId = InputHelper.readNonEmpty("Medicine id: ");
                        System.out.println(controller.confirmDose(this, medId));
                        break;
                    case 7:
                        String skipId = InputHelper.readNonEmpty("Medicine id to skip: ");
                        System.out.println(controller.skipDose(this, skipId));
                        break;
                    case 3:
                        System.out.println(controller.getHistoryText(this));
                        break;
                    case 4:
                        System.out.println(controller.getHabitTipsText(this));
                        break;
                    case 5:
                        System.out.println(controller.pressEmergency(this));
                        break;
                    case 6:
                        changeAlarmMode();
                        controller.saveAll();
                        break;
                    case 0:
                        System.out.println("Logged out.");
                        break;
                    default:
                        break;
                }
            } catch (PillBoxException e) {
                System.out.println("Error: " + e.getMessage());
            }
        } while (choice != 0);
    }
}
