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

    /** Alert log path (public so FileManager's data reset can clear it too). */
    public static final String ALERT_FILE = "logs/caregiver_alerts.txt";

    /** Saves the alert to the alert file and returns the text to show.
     *  Timestamp: real system time (use only for audit-style app activity). */
    public String sendAlert(Caregiver c, String message) {
        return sendAlert(c, message,
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
    }

    /**
     * Saves the alert with the GIVEN timestamp. Medication-event alerts
     * (missed dose, low stock, emergency press) pass the SIMULATED date and
     * time from PillBoxController, so the alert log matches the pill box's
     * clock instead of the computer's clock.
     */
    public String sendAlert(Caregiver c, String message, String timestamp) {
        String line = timestamp + "|" + c.getId() + "|" + message.replace("|", " ");
        new File("logs").mkdirs();
        boolean saved = true;
        try (FileWriter fw = new FileWriter(ALERT_FILE, true)) {
            fw.write(line + System.lineSeparator());
        } catch (IOException e) {
            // The alert cannot be stored; the problem is reported to the caller
            // instead of being silently hidden (Batch 2 fix).
            saved = false;
        }
        String suffix = saved ? "" : "  [WARNING: could not save this alert to "
                + ALERT_FILE + "]";
        return "[SIMULATED ALERT to " + c.getName() + " " + c.getPhone() + "] " + message + suffix;
    }

    /** Alert for a dose the patient did not take, stamped with simulated time. */
    public String missedDoseAlert(Caregiver c, Patient p, Medication m, String simTimestamp) {
        return sendAlert(c, p.getName() + " missed " + m.getName() + " at " + m.getTime() + ".",
                simTimestamp);
    }

    /** Low-stock alert, stamped with simulated time. */
    public String lowStockAlert(Caregiver c, Patient p, Medication m, String simTimestamp) {
        return sendAlert(c, "Low stock: " + p.getName() + " has only " + m.getStock()
                + " pills of " + m.getName() + " left.", simTimestamp);
    }
}
