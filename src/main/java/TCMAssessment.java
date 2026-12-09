/**
 * One saved AI Traditional Chinese Medicine health assessment record.
 *
 * Stored in data/tcm_assessments/assessments.txt (one record per line,
 * 15 pipe-delimited fields):
 *   assessmentId|patientId|assessmentType|dateTime|imagePath|patientInput|
 *   summary|observations|tcmInterpretation|dietary|lifestyle|wellness|
 *   warningSigns|disclaimer|demoMode
 *
 * Uses Wivo's plain-array + counter style (no Java Collections).
 */
public class TCMAssessment {

    /** Maximum TCM assessments stored in memory (plain array, no Collections). */
    public static final int MAX_ASSESSMENTS = 300;

    private final String assessmentId;
    private final String patientId;
    private final TCMAssessmentType assessmentType;
    private final String dateTime;       // yyyy-MM-dd HH:mm
    private String imagePath;            // "-" when no image is saved
    private final String patientInput;   // reported symptoms / questionnaire summary / notes
    private final String summary;        // short overview for lists and comparisons
    private final TCMAssessmentResult result;

    public TCMAssessment(String assessmentId,
                         String patientId,
                         TCMAssessmentType assessmentType,
                         String dateTime,
                         String imagePath,
                         String patientInput,
                         TCMAssessmentResult result) {
        this.assessmentId = assessmentId;
        this.patientId = patientId;
        this.assessmentType = assessmentType;
        this.dateTime = dateTime;
        this.imagePath = (imagePath == null || imagePath.trim().isEmpty()) ? "-" : imagePath.trim();
        this.patientInput = (patientInput == null || patientInput.trim().isEmpty()) ? "-" : patientInput.trim();
        this.result = result;
        this.summary = result.buildShortSummary();
    }

    public String getAssessmentId() { return assessmentId; }
    public String getPatientId() { return patientId; }
    public TCMAssessmentType getAssessmentType() { return assessmentType; }
    public String getDateTime() { return dateTime; }
    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) {
        this.imagePath = (imagePath == null || imagePath.trim().isEmpty()) ? "-" : imagePath.trim();
    }
    public boolean hasStoredImage() {
        return TCMImageRecord.isValidStoredPath(imagePath);
    }
    public String getPatientInput() { return patientInput; }
    public String getSummary() { return summary; }
    public TCMAssessmentResult getResult() { return result; }
    public boolean isDemoMode() { return result.isDemoMode(); }

    /** Escapes pipes and line breaks so a full structured record stays on one line. */
    private static String encodeField(String s) {
        if (s == null || s.isEmpty()) {
            return "-";
        }
        return s.replace("\\", "\\\\")
                .replace("|", "/")
                .replace("\r", "")
                .replace("\n", "\\n");
    }

    /** Restores escaped line breaks and backslashes when loading from disk. */
    private static String decodeField(String s) {
        if (s == null || "-".equals(s)) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char next = s.charAt(i + 1);
                if (next == 'n') {
                    out.append('\n');
                    i++;
                } else if (next == '\\') {
                    out.append('\\');
                    i++;
                } else {
                    out.append(c);
                }
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** Serialises this assessment to a single pipe-separated line. */
    public String toLine() {
        return encodeField(assessmentId) + "|"
                + encodeField(patientId) + "|"
                + assessmentType.getCode() + "|"
                + encodeField(dateTime) + "|"
                + encodeField(imagePath) + "|"
                + encodeField(patientInput) + "|"
                + encodeField(summary) + "|"
                + encodeField(result.getObservations()) + "|"
                + encodeField(result.getTcmInterpretation()) + "|"
                + encodeField(result.getDietarySuggestions()) + "|"
                + encodeField(result.getLifestyleSuggestions()) + "|"
                + encodeField(result.getWellnessRecommendations()) + "|"
                + encodeField(result.getWarningSigns()) + "|"
                + encodeField(result.getMedicalDisclaimer()) + "|"
                + (result.isDemoMode() ? "DEMO" : "LIVE");
    }

    /** Parses a single line from assessments.txt, or returns null if malformed/unsafe. */
    public static TCMAssessment fromLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return null;
        }
        String[] p = line.split("\\|", -1);
        if (p.length < 15) {
            return null;
        }
        TCMAssessmentType type = TCMAssessmentType.fromCode(p[2]);
        if (type == null) {
            return null;
        }
        String imgPath = decodeField(p[4]);
        if (imgPath.isEmpty()) {
            imgPath = "-";
        } else if (!TCMImageRecord.isValidStoredPath(imgPath)) {
            // Security: reject unsafe image paths (e.g. "..", absolute paths)
            imgPath = "-";
        }
        boolean demo = "DEMO".equalsIgnoreCase(p[14].trim());
        TCMAssessmentResult res = new TCMAssessmentResult(
                type,
                decodeField(p[7]),
                decodeField(p[8]),
                decodeField(p[9]),
                decodeField(p[10]),
                decodeField(p[11]),
                decodeField(p[12]),
                decodeField(p[13]),
                demo
        );
        return new TCMAssessment(
                decodeField(p[0]),
                decodeField(p[1]),
                type,
                decodeField(p[3]),
                imgPath,
                decodeField(p[5]),
                res
        );
    }

    @Override
    public String toString() {
        return dateTime + "  [" + assessmentType.getEnglishTitle() + "]"
                + (isDemoMode() ? " (Demo)" : "") + "  -  " + assessmentId;
    }
}
