import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Simulated caregiver alerts (SMS/WhatsApp). Nothing is really sent:
 * the message is printed and appended to logs/caregiver_alerts.txt.
 * Owner: Member 3 (Data, files and alerts).
 * File format (caregiver_alerts.txt): timestamp|caregiverId|message
 * A real SMS or WhatsApp gateway could replace sendAlert() in future.
 */
public class AlertManager {

    private static final String ALERT_FILE = "logs/caregiver_alerts.txt";

    /** Prints the alert and saves it to the alert file. */
    public void sendAlert(Caregiver c, String message) {
        System.out.println("[SMS/WHATSAPP SIMULATED to " + c.getName() + " "
                + c.getPhone() + "] " + message);
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        String line = time + "|" + c.getId() + "|" + message.replace("|", " ");
        new File("logs").mkdirs();
        try (FileWriter fw = new FileWriter(ALERT_FILE, true)) {
            fw.write(line + System.lineSeparator());
        } catch (IOException e) {
            System.out.println("Could not save the alert to file.");
        }
    }

    /** Alert for a dose the patient did not confirm. */
    public void missedDoseAlert(Caregiver c, Patient p, Medication m) {
        sendAlert(c, p.getName() + " missed " + m.getName() + " at " + m.getTime() + ".");
    }

    /** Alert when stock drops below the limit. */
    public void lowStockAlert(Caregiver c, Patient p, Medication m) {
        sendAlert(c, "Low stock: " + p.getName() + " has only " + m.getStock()
                + " pills of " + m.getName() + " left.");
    }
}
