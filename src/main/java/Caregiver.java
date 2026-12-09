/**
 * A caregiver who sets up medicines and receives alerts for linked patients.
 * Owner: Member 2 (Users and menus).
 * showMenu() is a temporary console menu: it asks questions and prints what
 * PillBoxController returns. The GUI replaces it later.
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

    /** Links a patient id to this caregiver (ignores null/empty and duplicates). Returns false if full. */
    public boolean addPatientId(String patientId) {
        if (patientId == null || patientId.trim().isEmpty()) {
            return false;
        }
        String trimmed = patientId.trim();
        if (looksAfter(trimmed)) {
            return true;
        }
        if (patientCount >= MAX_PATIENTS) {
            return false;
        }
        patientIds[patientCount] = trimmed;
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

    /** Console only: lets the caregiver change their own name and password. */
    public void modifyAccount() {
        String newName = InputHelper.readNonEmpty("New name: ");
        String newPw = InputHelper.readNonEmpty("New password (min 4 characters): ");
        if (!InputHelper.isValidPassword(newPw)) {
            System.out.println("Password must be at least 4 characters and must not contain '|'.");
            return;
        }
        setName(newName);
        setPassword(newPw);
        System.out.println("Account updated.");
    }

    /** Caregiver text menu (temporary, for testing the backend). */
    @Override
    public void showMenu(PillBoxController controller) {
        int choice;
        do {
            System.out.println("\n===== CAREGIVER APP (" + name + ") =====");
            System.out.println("1. Register patient");
            System.out.println("2. Add medicine");
            System.out.println("3. Check medicine stock");
            System.out.println("4. View alerts");
            System.out.println("5. View dose log");
            System.out.println("6. View weekly report");
            System.out.println("7. Get AI summary");
            System.out.println("8. Modify account");
            System.out.println("0. Logout");
            choice = InputHelper.readInt("Choose: ", 0, 8);
            try {
                switch (choice) {
                    case 1:
                        String pid = InputHelper.readNonEmpty("New patient id: ");
                        String pname = InputHelper.readNonEmpty("Patient name: ");
                        String ppw = InputHelper.readNonEmpty("Patient password: ");
                        System.out.println(controller.registerPatient(this, pid, pname, ppw, "LOUD"));
                        break;
                    case 2:
                        String patientId = InputHelper.readNonEmpty("Patient id: ");
                        String medId = InputHelper.readNonEmpty("Medicine id: ");
                        String medName = InputHelper.readNonEmpty("Medicine name: ");
                        String dose = InputHelper.readNonEmpty("Dose (e.g. 500mg): ");
                        String time = InputHelper.readNonEmpty("Time (HH:mm): ");
                        String days = InputHelper.readNonEmpty("Days (DAILY or MON,WED): ");
                        int stock = InputHelper.readInt("Stock (pills): ", 0, 1000);
                        String remarks = InputHelper.readLine("Side-effect remarks (optional): ");
                        System.out.println(controller.addMedicine(this, patientId, medId, medName,
                                dose, time, days, stock, remarks));
                        break;
                    case 3:
                        System.out.println(controller.getStockText(this));
                        break;
                    case 4:
                        System.out.println(controller.getAlertsText(this));
                        break;
                    case 5:
                        System.out.println(controller.getDoseLogText(this));
                        break;
                    case 6:
                        String rid = InputHelper.readNonEmpty("Patient id: ");
                        System.out.println(controller.getWeeklyReportText(this, rid));
                        break;
                    case 7:
                        String sid = InputHelper.readNonEmpty("Patient id: ");
                        System.out.println(controller.getAISummaryText(this, sid));
                        break;
                    case 8:
                        modifyAccount();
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
