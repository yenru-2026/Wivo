import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Simulated caregiver alerts (app notification / SMS). Nothing is really sent:
 * the message is saved to logs/caregiver_alerts.txt and RETURNED as text,
 * so the menu or the GUI decides how to show it.
 * Owner: Member 3 (Data, files and alerts).
 * File format (caregiver_alerts.txt): timestamp|caregiverId|message
 * A real SMS or WhatsApp gateway could replace sendAlert() in future.
 */
public class AlertManager {

    private static final String ALERT_FILE = "logs/caregiver_alerts.txt";

    /** Saves the alert to the alert file and returns the text to show. */
    public String sendAlert(Caregiver c, String message) {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        String line = time + "|" + c.getId() + "|" + message.replace("|", " ");
        new File("logs").mkdirs();
        try (FileWriter fw = new FileWriter(ALERT_FILE, true)) {
            fw.write(line + System.lineSeparator());
        } catch (IOException e) {
            // TODO (Member 3): throw a custom exception here instead of ignoring the error.
        }
        return "[SIMULATED ALERT to " + c.getName() + " " + c.getPhone() + "] " + message;
    }

    /** Alert for a dose the patient did not take. Returns the alert text. */
    public String missedDoseAlert(Caregiver c, Patient p, Medication m) {
        return sendAlert(c, p.getName() + " missed " + m.getName() + " at " + m.getTime() + ".");
    }

    /** Alert when stock drops below the limit. Returns the alert text. */
    public String lowStockAlert(Caregiver c, Patient p, Medication m) {
        return sendAlert(c, "Low stock: " + p.getName() + " has only " + m.getStock()
                + " pills of " + m.getName() + " left.");
    }
}
