/**
 * One record of an AI Visual Health Observation: a photo uploaded by a
 * patient (face, tongue, hands, fingernails or other), the path of the
 * saved image file, and the AI observation text that was produced for it.
 * Owner: Member 1 (core, on behalf of Member 4's AI area).
 *
 * File format (data/health_images/records.txt, one record per line,
 * fields separated by '|'):
 *   recordId|patientId|category|imagePath|uploadDate|observation|notes
 *
 * Notes is an optional free-text field (empty is stored as "-" so old
 * lines stay readable and the field count never drops). The observation
 * and notes text is sanitised IN the constructor: pipes and line breaks
 * are replaced (paragraphs become " / "), so a record always stays on one
 * line with exactly 7 fields even if the AI reply has multiple paragraphs.
 * On load, fromLine additionally rejects unknown categories and image
 * paths outside data/health_images/ (no "..", no absolute paths).
 */
public class HealthImageRecord {

    /** Valid upload categories, shown as dropdown options in the GUI. */
    public static final String[] CATEGORIES =
            {"FACE", "TONGUE", "HANDS", "FINGERNAILS", "OTHER"};

    /** Maximum records the system can store (assignment style: plain
     *  arrays with a separate counter, no Java Collections). */
    public static final int MAX_RECORDS = 200;

    private String recordId;      // unique, e.g. H0001
    private String patientId;     // patient whose photo it is
    private String category;      // one of CATEGORIES
    private String imagePath;     // relative path of the saved image
    private String uploadDate;    // real date+time of upload, yyyy-MM-dd HH:mm
    private String observation;   // AI observation text (descriptive, not a diagnosis)
    private String notes;         // optional patient/caregiver notes

    public HealthImageRecord(String recordId, String patientId, String category,
                             String imagePath, String uploadDate,
                             String observation, String notes) {
        this.recordId = recordId;
        this.patientId = patientId;
        this.category = category;
        this.imagePath = imagePath;
        this.uploadDate = uploadDate;
        // AI replies can contain pipes and multi-paragraph line breaks; a
        // record must stay on ONE line with exactly 7 fields, so the text
        // is sanitised here defensively (never trust the caller).
        this.observation = sanitise(observation);
        this.notes = notes == null || notes.isEmpty() ? "-" : sanitise(notes);
    }

    /** One line, no pipes, no line breaks (paragraphs become " / "). */
    private static String sanitise(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("|", " ").replace("\r", " ").replace("\n", " / ").trim();
    }

    public String getRecordId() { return recordId; }
    public String getPatientId() { return patientId; }
    public String getCategory() { return category; }
    public String getImagePath() { return imagePath; }
    public String getUploadDate() { return uploadDate; }
    public String getObservation() { return observation; }
    public String getNotes() { return notes; }

    /** Sets or extends the optional notes (kept on one line, no '|'). */
    public void setNotes(String notes) {
        this.notes = (notes == null || notes.trim().isEmpty())
                ? "-" : sanitise(notes);
    }

    /** Stores the AI observation text (sanitised: one line, no pipes). */
    public void setObservation(String observation) {
        this.observation = sanitise(observation);
    }

    /** Converts this record to one line for records.txt. */
    public String toLine() {
        return recordId + "|" + patientId + "|" + category + "|" + imagePath + "|"
                + uploadDate + "|" + observation + "|" + notes;
    }

    /** Builds a HealthImageRecord from one line of records.txt.
     *  Returns null if the line is too short, the category is unknown, or
     *  the image path is outside the data/health_images/ directory. */
    public static HealthImageRecord fromLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return null;
        }
        String[] p = line.split("\\|", -1);
        if (p.length < 7 || p[0].trim().isEmpty() || p[1].trim().isEmpty()) {
            return null;
        }
        // Validate the category against the known set; unknown -> skip the line.
        boolean known = false;
        for (int i = 0; i < CATEGORIES.length; i++) {
            if (CATEGORIES[i].equals(p[2])) {
                known = true;
            }
        }
        if (!known) {
            return null;
        }
        // Only images inside the health_images folder are accepted: blocks
        // ".." escapes, absolute paths and other unsafe values.
        if (!isValidImagePath(p[3])) {
            return null;
        }
        return new HealthImageRecord(p[0], p[1], p[2], p[3], p[4], p[5],
                "-".equals(p[6]) ? "" : p[6]);
    }

    /**
     * True only for safe relative image paths inside data/health_images/
     * (forward slashes, no "..", no drive letters, no absolute paths,
     * JPG/JPEG/PNG extension). Anything else is rejected on load.
     */
    public static boolean isValidImagePath(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }
        if (path.contains("..") || path.contains(":") || path.contains("\\")
                || path.startsWith("/") || !path.startsWith("data/health_images/")) {
            return false;
        }
        String lower = path.toLowerCase();
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png");
    }

    @Override
    public String toString() {
        return uploadDate + "  " + category + "  " + (observation.isEmpty()
                ? "(no observation yet)" : observation);
    }
}
