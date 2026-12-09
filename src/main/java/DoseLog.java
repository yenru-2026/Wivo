/**
 * One record of a dose that was taken, skipped or missed.
 * Owner: Member 3 (Data, files and alerts).
 * File format (dose_log.txt): patientId|medicine|date|time|status
 * status is TAKEN, MISSED or SKIPPED.
 */
public class DoseLog {

    private String patientId;
    private String medName;
    private String date;     // yyyy-MM-dd
    private String time;     // HH:mm
    private String status;   // TAKEN, MISSED or SKIPPED

    public DoseLog(String patientId, String medName, String date, String time, String status) {
        this.patientId = patientId;
        this.medName = medName;
        this.date = date;
        this.time = time;
        this.status = status;
    }

    public String getPatientId() { return patientId; }
    public String getMedName() { return medName; }
    public String getDate() { return date; }
    public String getTime() { return time; }
    public String getStatus() { return status; }

    /** Converts this record to one line for dose_log.txt. */
    public String toLine() {
        return patientId + "|" + medName + "|" + date + "|" + time + "|" + status;
    }

    /** Builds a DoseLog from one line. Returns null if the line is bad. */
    public static DoseLog fromLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return null;
        }
        String[] p = line.split("\\|", -1);
        if (p.length < 5 || p[0].trim().isEmpty() || p[1].trim().isEmpty()
                || p[2].trim().isEmpty() || p[3].trim().isEmpty()) {
            return null;
        }
        String st = p[4].trim();
        if (!"TAKEN".equals(st) && !"MISSED".equals(st) && !"SKIPPED".equals(st)) {
            return null;
        }
        return new DoseLog(p[0].trim(), p[1].trim(), p[2].trim(), p[3].trim(), st);
    }

    @Override
    public String toString() {
        return date + " " + time + "  " + medName + "  " + status;
    }
}
