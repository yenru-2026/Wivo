/**
 * Supported assessment types in the AI Traditional Chinese Medicine Assistant.
 * English-only titles, descriptions, and image-requirement flags.
 */
public enum TCMAssessmentType {

    TONGUE(
            "TONGUE",
            "Tongue Analysis",
            "Upload a clear tongue photo to review visible colour, coating, and shape from a traditional wellness perspective.",
            true
    ),
    FACE(
            "FACE",
            "Facial Complexion Analysis",
            "Upload a front-facing photo in natural light for preliminary observations on complexion and skin appearance.",
            true
    ),
    WOUND(
            "WOUND",
            "Wound Assessment",
            "Upload a wound or skin injury photo for preliminary visual observations, safe care guidance, and warning signs.",
            true
    ),
    CONSULTATION(
            "CONSULTATION",
            "Health Consultation",
            "Answer optional wellness questions or describe your symptoms to receive preliminary TCM-inspired lifestyle and dietary guidance.",
            false
    );

    private final String code;
    private final String englishTitle;
    private final String description;
    private final boolean imageBased;

    TCMAssessmentType(String code, String englishTitle,
                      String description, boolean imageBased) {
        this.code = code;
        this.englishTitle = englishTitle;
        this.description = description;
        this.imageBased = imageBased;
    }

    public String getCode() {
        return code;
    }

    public String getEnglishTitle() {
        return englishTitle;
    }

    public String getFullTitle() {
        return englishTitle;
    }

    public String getDescription() {
        return description;
    }

    public boolean isImageBased() {
        return imageBased;
    }

    /** Parses a stored code back to a TCMAssessmentType, or null if unknown. */
    public static TCMAssessmentType fromCode(String code) {
        if (code == null) {
            return null;
        }
        String trimmed = code.trim().toUpperCase();
        TCMAssessmentType[] all = values();
        for (int i = 0; i < all.length; i++) {
            if (all[i].code.equals(trimmed)) {
                return all[i];
            }
        }
        return null;
    }
}
