
/**
 * Temporary console "waiter": shows the start menu, asks the user questions and
 * prints what PillBoxController returns. All real work is done in PillBoxController.
 * The GUI will replace this class later.
 * Owner: Member 1 (Core and schedule).
 */
public class ConsoleApp {

    private PillBoxController controller = new PillBoxController();

    /**
     * Runs the start menu until the user exits.
     */
    public void run() {
        controller.initialize();
        int choice;
        do {
            System.out.println("\n===== SMART PILL BOX SIMULATOR =====");
            System.out.println("Simulated time: " + controller.getCurrentDay()
                    + " " + controller.getCurrentTime());
            System.out.println("1. Login");
            System.out.println("2. Register account");
            System.out.println("3. Set simulated day and time");
            System.out.println("4. Simulate: time passed, dose not taken (MISSED)");
            System.out.println("0. Exit");
            choice = InputHelper.readInt("Choose: ", 0, 4);
            switch (choice) {
                case 1: login(); break;
                case 2: registerAccount(); break;
                case 3: setTime(); break;
                case 4: System.out.println(controller.markMissedDoses()); break;
                case 0:
                    controller.saveAll();
                    System.out.println("Data saved. Goodbye.");
                    break;
                default:
                    break;
            }
        } while (choice != 0);
    }

    /**
     * Asks for id and password, then opens that user's menu.
     */
    private void login() {
        String id = InputHelper.readLine("User id: ");
        String pw = InputHelper.readLine("Password: ");
        try {
            User user = controller.login(id, pw);
            user.showMenu(controller);
        } catch (LoginFailedException e) {
            System.out.println("Login failed: " + e.getMessage());
        }
    }

    /**
     * Asks for a day and time, sets the simulated clock and shows any alarms
     * that are due.
     */
    private void setTime() {
        for (int i = 0; i < AlarmSchedule.DAYS.length; i++) {
            System.out.println((i + 1) + ". " + AlarmSchedule.DAYS[i]);
        }
        int d = InputHelper.readInt("Choose day: ", 1, 7);
        String t = InputHelper.readLine("Time (HH:mm, e.g. 08:00): ");
        try {
            controller.setSimulatedTime(AlarmSchedule.DAYS[d - 1], t);
            System.out.println("Simulated time is now " + controller.getCurrentDay()
                    + " " + controller.getCurrentTime() + ".");
            String alarms = controller.getDueAlarmText();
            if (!alarms.isEmpty()) {
                System.out.println(alarms);
            }
        } catch (InvalidInputException e) {
            System.out.println("Invalid input: " + e.getMessage());
        }
    }

    /**
     * Member 2: creates a new caregiver account (patients are registered by a
     * caregiver).
     */
    private void registerAccount() {
        System.out.println("--- Register caregiver account ---");
        String id = InputHelper.readNonEmpty("New id (e.g. C002): ").toUpperCase();
        if (!InputHelper.isValidId(id)) {
            System.out.println("Invalid input: Id must be 3-10 letters/digits, e.g. C002.");
            return;
        }
        if (controller.findPatient(id) != null || controller.findCaregiver(id) != null) {
            System.out.println("Invalid input: Id " + id + " is already used.");
            return;
        }
        String name = InputHelper.readNonEmpty("Name: ");
        String password = InputHelper.readNonEmpty("Password (min 4 characters): ");
        if (!InputHelper.isValidPassword(password)) {
            System.out.println("Invalid input: Password must be at least 4 characters.");
            return;
        }
        String phone = InputHelper.readPhone("Phone (e.g. 012-3456789): ");
        if (controller.addCaregiver(new Caregiver(id, name, password, phone))) {
            controller.saveAll();
            System.out.println("Caregiver account " + id + " created. You can now log in.");
        } else {
            System.out.println("The system is full, cannot add more caregivers.");
        }
    }
}
