/**
 * Structured output of an AI Traditional Chinese Medicine health assessment.
 * Separates observations, traditional TCM perspectives (or wound concerns),
 * dietary suggestions, lifestyle suggestions, general wellness guidance,
 * warning signs, and the mandatory medical disclaimer so the GUI can display
 * clear cards instead of one unformatted paragraph.
 *
 * Uses no Java Collections.
 */
public class TCMAssessmentResult {

    public static final String STANDARD_DISCLAIMER =
            "AI Traditional Chinese Medicine Health Assessment Disclaimer: "
            + "This assessment provides AI-generated preliminary observations and general wellness "
            + "information inspired by Traditional Chinese Medicine. It is NOT a medical diagnosis "
            + "and does not replace professional medical advice, examination, or treatment. "
            + "AI image analysis may be affected by lighting, camera quality, and individual differences. "
            + "Do not stop or change any prescribed medication based on these results. "
            + "Please consult a qualified healthcare professional for persistent, worsening, or concerning symptoms, "
            + "and seek immediate emergency care for urgent medical situations.";

    private final TCMAssessmentType assessmentType;
    private final String observations;
    private final String tcmInterpretation;
    private final String dietarySuggestions;
    private final String lifestyleSuggestions;
    private final String wellnessRecommendations;
    private final String warningSigns;
    private final String medicalDisclaimer;
    private final boolean demoMode;

    public TCMAssessmentResult(TCMAssessmentType assessmentType,
                               String observations,
                               String tcmInterpretation,
                               String dietarySuggestions,
                               String lifestyleSuggestions,
                               String wellnessRecommendations,
                               String warningSigns,
                               String medicalDisclaimer,
                               boolean demoMode) {
        this.assessmentType = assessmentType;
        this.observations = nonEmpty(observations, "No specific visual or symptom observations were returned.");
        this.tcmInterpretation = nonEmpty(tcmInterpretation,
                "Preliminary traditional wellness interpretation is not available for this entry.");
        this.dietarySuggestions = nonEmpty(dietarySuggestions,
                "Maintain a balanced, moderate diet with adequate hydration.");
        this.lifestyleSuggestions = nonEmpty(lifestyleSuggestions,
                "Prioritise regular rest, gentle daily movement, and consistent routines.");
        this.wellnessRecommendations = nonEmpty(wellnessRecommendations,
                "Monitor how you feel over time and share any ongoing changes with a healthcare professional.");
        this.warningSigns = nonEmpty(warningSigns,
                "Seek professional medical assessment if symptoms persist, worsen, or feel unusual.");
        this.medicalDisclaimer = (medicalDisclaimer == null || medicalDisclaimer.trim().isEmpty())
                ? STANDARD_DISCLAIMER : medicalDisclaimer.trim();
        this.demoMode = demoMode;
    }

    private static String nonEmpty(String value, String fallback) {
        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }
        return value.trim();
    }

    public TCMAssessmentType getAssessmentType() { return assessmentType; }
    public String getObservations() { return observations; }
    public String getTcmInterpretation() { return tcmInterpretation; }
    public String getDietarySuggestions() { return dietarySuggestions; }
    public String getLifestyleSuggestions() { return lifestyleSuggestions; }
    public String getWellnessRecommendations() { return wellnessRecommendations; }
    public String getWarningSigns() { return warningSigns; }
    public String getMedicalDisclaimer() { return medicalDisclaimer; }
    public boolean isDemoMode() { return demoMode; }

    /** Builds a concise one-paragraph summary suitable for history lists & comparisons. */
    public String buildShortSummary() {
        String prefix = demoMode ? "[DEMO] " : "";
        String obs = observations.replace("\r", " ").replace("\n", " ").trim();
        if (obs.length() > 140) {
            obs = obs.substring(0, 137) + "...";
        }
        return prefix + obs;
    }

    /** Formats all structured sections as clean plain text (for comparison or export). */
    public String toFormattedText() {
        StringBuilder sb = new StringBuilder();
        if (demoMode) {
            sb.append("[DEMO / MOCK MODE - Simulated Demonstration Result, Not Live AI]\n\n");
        }
        sb.append("Assessment Type: ").append(assessmentType.getFullTitle()).append("\n\n");
        sb.append(getObservationsHeading()).append(":\n").append(observations).append("\n\n");
        sb.append(getInterpretationHeading()).append(":\n").append(tcmInterpretation).append("\n\n");
        sb.append(getDietaryHeading()).append(":\n").append(dietarySuggestions).append("\n\n");
        sb.append(getLifestyleHeading()).append(":\n").append(lifestyleSuggestions).append("\n\n");
        sb.append(getWellnessHeading()).append(":\n").append(wellnessRecommendations).append("\n\n");
        sb.append("Warning Signs & Medical Attention:\n").append(warningSigns).append("\n\n");
        sb.append("Medical Disclaimer:\n").append(medicalDisclaimer);
        return sb.toString();
    }

    /** Context-appropriate heading for observations section. */
    public String getObservationsHeading() {
        if (assessmentType == TCMAssessmentType.TONGUE) return "Visual Observations (Tongue)";
        if (assessmentType == TCMAssessmentType.FACE) return "Facial Observations";
        if (assessmentType == TCMAssessmentType.WOUND) return "Wound Observations";
        return "Symptom Summary";
    }

    /** Context-appropriate heading for interpretation / concerns section. */
    public String getInterpretationHeading() {
        if (assessmentType == TCMAssessmentType.WOUND) {
            return "Potential Concerns";
        }
        return "TCM-Inspired Interpretation (Traditional Perspective Only)";
    }

    /** Context-appropriate heading for dietary / care section. */
    public String getDietaryHeading() {
        if (assessmentType == TCMAssessmentType.WOUND) {
            return "Wound Care Guidance";
        }
        return "Dietary Suggestions";
    }

    /** Context-appropriate heading for lifestyle / things-to-avoid section. */
    public String getLifestyleHeading() {
        if (assessmentType == TCMAssessmentType.WOUND) {
            return "Things to Avoid";
        }
        return "Lifestyle Recommendations";
    }

    /** Context-appropriate heading for general wellness section. */
    public String getWellnessHeading() {
        if (assessmentType == TCMAssessmentType.WOUND) {
            return "General Recovery & Monitoring Tips";
        }
        return "General Wellness Advice";
    }
}
