import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

/**
 * Builds the weekly report text and saves it to the reports/ folder.
 * Owner: Member 4 (AI, logs and reports).
 */
public class ReportGenerator {

    /**
     * Builds the weekly report for one patient.
     * aiText may be an AI suggestion, or null/empty if the AI was unavailable.
     */
    public String generateWeeklyReport(Patient p, DoseLog[] logs, int logCount, String aiText, String weekStart, String weekEnd) {
        int taken = 0;
        int missed = 0;
        int skipped = 0;
        for (int i = 0; i < logCount; i++) {
            if (logs[i].getPatientId().equals(p.getId()) && logs[i].getDate().compareTo(weekStart) >= 0 && logs[i].getDate().compareTo(weekEnd) <= 0) {
                if (logs[i].getStatus().equals("TAKEN")) taken++;
                else if (logs[i].getStatus().equals("MISSED")) missed++;
                else if (logs[i].getStatus().equals("SKIPPED")) skipped++;
            }
        }
        int total = taken + missed + skipped;
        int rate = (total == 0) ? 0 : (taken * 100) / total;

        StringBuilder sb = new StringBuilder();
        sb.append("WEEKLY REPORT - ").append(p.getName()).append(" (").append(p.getId()).append(")\n");
        sb.append("Taken: ").append(taken).append(" | Missed: ").append(missed)
                .append(" | Skipped: ").append(skipped).append("\n");
        sb.append("Adherence: ").append(rate).append("%\n");
        for (int m = 0; m < p.getMedCount(); m++) {
            Medication med = p.getMedication(m);
            if (med.isLowStock()) {
                sb.append("Low stock: ").append(med.getName()).append(" (")
                        .append(med.getStock()).append(" left)\n");
            }
        }
        if (aiText == null || aiText.isEmpty()) {
            sb.append("AI suggestion: unavailable\n");
        } else {
            sb.append("AI suggestion: ").append(aiText).append("\n");
        }
        return sb.toString();
    }

    /** Saves the report text to reports/report_<patientId>.txt and returns the file path,
     *  or null if the file could not be written (the caller must not claim it was saved). */
    public String saveToFile(String patientId, String text) {
        new File("reports").mkdirs();
        String path = "reports/report_" + patientId + ".txt";
        try (FileWriter fw = new FileWriter(path)) {
            fw.write(text);
        } catch (IOException e) {
            System.out.println("Could not save the report file.");
            return null;
        }
        return path;
    }
}
