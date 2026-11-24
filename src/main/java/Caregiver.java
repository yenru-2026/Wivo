/**
 * A caregiver who sets up medicines and receives alerts for linked patients.
 * Owner: Member 2 (Users and menus).
 */
public class Caregiver extends User {

    public static final int MAX_PATIENTS = 10;

    private String phone;
    private String[] patientIds = new String[MAX_PATIENTS];
    private int patientCount = 0;

    /** Creates a caregiver with a phone number (used in simulated alerts). */
    public Caregiver(String id, String name, String password, String phone) {
        super(id, name, password);
        this.phone = phone;
    }

    @Override
    public String getRole() { return "CAREGIVER"; }

    public String getPhone() { return phone; }

    public void setPhone(String phone) { this.phone = phone; }

    /** Links a patient id to this caregiver. Returns false if full. */
    public boolean addPatientId(String patientId) {
        if (patientCount >= MAX_PATIENTS) {
            return false;
        }
        patientIds[patientCount] = patientId;
        patientCount++;
        return true;
    }

    public String getPatientId(int index) { return patientIds[index]; }

    public int getPatientCount() { return patientCount; }

    /** Returns true if this caregiver looks after the given patient id. */
    public boolean looksAfter(String patientId) {
        for (int i = 0; i < patientCount; i++) {
            if (patientIds[i].equals(patientId)) {
                return true;
            }
        }
        return false;
    }

    /** Lets the caregiver change their own name and password. */
    public void modifyAccount() {
        setName(InputHelper.readNonEmpty("New name: "));
        setPassword(InputHelper.readNonEmpty("New password: "));
        System.out.println("Account updated.");
    }

    /** Caregiver text menu. */
    @Override
    public void showMenu(PillBoxController controller) {
        int choice;
        do {
            System.out.println("\n===== PILL BOX - CAREGIVER (" + name + ") =====");
            System.out.println("1. Register patient");
            System.out.println("2. Add / update medicines");
            System.out.println("3. Check medicine stock");
            System.out.println("4. View missed-dose alerts");
            System.out.println("5. View dose log");
            System.out.println("6. View weekly report");
            System.out.println("7. Get AI summary");
            System.out.println("8. Modify account");
            System.out.println("0. Logout");
            choice = InputHelper.readInt("Choose: ", 0, 8);
            switch (choice) {
                case 1: controller.registerPatient(this); break;
                case 2: controller.updateMedicines(this); break;
                case 3: controller.checkStock(this); break;
                case 4: controller.showMissedAlerts(this); break;
                case 5: controller.showDoseLog(this); break;
                case 6: controller.showWeeklyReport(this); break;
                case 7: controller.askAISummary(this); break;
                case 8: modifyAccount(); break;
                case 0: System.out.println("Logged out."); break;
                default: break;
            }
        } while (choice != 0);
    }
}
