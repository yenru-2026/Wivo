/**
 * Abstract base service for the AI Traditional Chinese Medicine Assistant.
 *
 * Encapsulates shared AI communication via AIHelper, strict medical-safety
 * guardrails, urgent red-flag detection, structured response parsing, and
 * clearly-labelled Demo/Mock fallback handling.
 *
 * Subclasses:
 * - TCMImageAnalysisService (Tongue, Facial Complexion, Wound image analysis)
 * - TCMHealthConsultationService (Symptom questionnaire & consultation)
 *
 * Uses no Java Collections.
 */
public abstract class TCMAnalysisService {

    /** Shared medical-safety system instruction applied to every TCM AI call. */
    protected static final String BASE_SYSTEM_PROMPT =
            "You are a gentle, clear, safety-first health wellness assistant embedded in Wivo, "
            + "a medication management app used by patients including elderly users.\n"
            + "STRICT MEDICAL SAFETY RULES:\n"
            + "1. NEVER diagnose any disease, illness, anaemia, nutritional deficiency, infection, "
            + "or internal organ dysfunction.\n"
            + "2. NEVER prescribe medication, supplements, or herbal formulas, and NEVER suggest "
            + "changing, stopping, or overriding any existing prescribed medication.\n"
            + "3. Clearly distinguish between: (a) what is visibly observed in a photo, (b) what the "
            + "patient reported, (c) traditional TCM-inspired wellness perspectives (always framed "
            + "with uncertainty such as 'in traditional Chinese medicine perspectives, this may be "
            + "associated with...'), and (d) medically established concerns.\n"
            + "4. NEVER invent or guess image details when an image is dark, blurry, cropped, or unclear.\n"
            + "5. NEVER infer sensitive personal characteristics (such as ethnicity, age, or identity).\n"
            + "6. Use warm, plain, everyday language that elderly patients can easily understand. "
            + "Avoid overly technical medical jargon.\n"
            + "7. Do NOT recommend harmful or extreme dietary restrictions.\n"
            + "8. Recognise potentially urgent symptoms and advise timely professional or emergency "
            + "medical care without giving false reassurance.\n"
            + "9. Follow the exact [SECTION] output tags requested in the user prompt. Plain text only "
            + "(no markdown asterisks or hashtags).\n"
            + "10. Respond strictly in English only. Do NOT include any Chinese characters or non-English words.";

    /** Keywords indicating potential urgent medical warning signs in patient notes. */
    private static final String[] URGENT_KEYWORDS = {
            "uncontrolled bleeding", "heavy bleeding", "won't stop bleeding", "severe pain",
            "spreading redness", "rapidly spreading", "high fever", "fever", "chest pain",
            "difficulty breathing", "shortness of breath", "fainting", "passed out",
            "pus", "foul smell", "swelling rapidly", "deep cut", "numbness", "confusion"
    };

    protected final AIHelper aiHelper;

    protected TCMAnalysisService(AIHelper aiHelper) {
        this.aiHelper = (aiHelper == null) ? new AIHelper() : aiHelper;
    }

    /** Returns true if live AI credentials are currently available. */
    public boolean isLiveAIAvailable() {
        return aiHelper.isConfigured();
    }

    /**
     * Parses a tagged AI response into a structured TCMAssessmentResult so the GUI
     * always displays cleanly separated sections instead of one long paragraph.
     */
    protected TCMAssessmentResult parseStructuredResponse(TCMAssessmentType type,
                                                          String rawReply,
                                                          String patientNotes,
                                                          boolean demoMode) {
        String text = (rawReply == null) ? "" : rawReply.replace("\r\n", "\n").trim();

        String obs = extractTaggedSection(text,
                new String[]{"[OBSERVATIONS]", "[WOUND_OBSERVATIONS]", "[FACIAL_OBSERVATIONS]",
                        "[VISUAL_OBSERVATIONS]", "[SYMPTOM_SUMMARY]"});
        String interp = extractTaggedSection(text,
                new String[]{"[INTERPRETATION]", "[TCM_INTERPRETATION]", "[TCM_PERSPECTIVE]",
                        "[POTENTIAL_CONCERNS]"});
        String dietary = extractTaggedSection(text,
                new String[]{"[DIETARY]", "[DIETARY_SUGGESTIONS]", "[WOUND_CARE]",
                        "[WOUND_CARE_GUIDANCE]"});
        String lifestyle = extractTaggedSection(text,
                new String[]{"[LIFESTYLE]", "[LIFESTYLE_RECOMMENDATIONS]", "[LIFESTYLE_ADJUSTMENTS]",
                        "[THINGS_TO_AVOID]"});
        String wellness = extractTaggedSection(text,
                new String[]{"[WELLNESS]", "[WELLNESS_ADVICE]", "[GENERAL_RECOMMENDATIONS]",
                        "[WELLNESS_RECOMMENDATIONS]"});
        String warnings = extractTaggedSection(text,
                new String[]{"[WARNING_SIGNS]", "[MEDICAL_ATTENTION]", "[RED_FLAGS]"});
        String disclaimer = extractTaggedSection(text,
                new String[]{"[DISCLAIMER]", "[MEDICAL_DISCLAIMER]"});

        // Graceful fallback if the AI ignored bracket tags and replied in free paragraphs
        if (obs.isEmpty() && interp.isEmpty() && dietary.isEmpty()) {
            obs = cleanPlainText(text);
            interp = (type == TCMAssessmentType.WOUND)
                    ? "Please review the visible details above carefully. A photograph alone cannot confirm or rule out infection or injury depth."
                    : "Traditional Chinese Medicine interpretations are preliminary wellness perspectives only and require in-person practitioner or medical evaluation.";
        }

        // Always append urgent medical guidance if patient notes mention red-flag symptoms
        if (containsUrgentKeyword(patientNotes)) {
            String urgentNotice = "URGENT NOTICE: Based on the symptoms you mentioned, please seek prompt "
                    + "professional medical evaluation (or urgent/emergency medical care if symptoms are severe "
                    + "or rapidly worsening).";
            if (warnings.isEmpty()) {
                warnings = urgentNotice;
            } else if (!warnings.toLowerCase().contains("urgent")) {
                warnings = urgentNotice + "\n\n" + warnings;
            }
        }

        // Guarantee standard safety disclaimer is always present
        if (disclaimer.isEmpty()) {
            disclaimer = TCMAssessmentResult.STANDARD_DISCLAIMER;
        } else if (!disclaimer.toLowerCase().contains("not a medical diagnosis")) {
            disclaimer = disclaimer + "\n\n" + TCMAssessmentResult.STANDARD_DISCLAIMER;
        }

        return new TCMAssessmentResult(
                type,
                cleanPlainText(obs),
                cleanPlainText(interp),
                cleanPlainText(dietary),
                cleanPlainText(lifestyle),
                cleanPlainText(wellness),
                cleanPlainText(warnings),
                cleanPlainText(disclaimer),
                demoMode
        );
    }

    /**
     * Extracts text following any of the candidate section tags up to the next
     * "[TAG]" header. Uses plain arrays and simple string scans (no Collections).
     */
    private static String extractTaggedSection(String text, String[] candidateTags) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        String upper = text.toUpperCase();
        int matchStart = -1;
        int matchLen = 0;

        for (int i = 0; i < candidateTags.length; i++) {
            int idx = upper.indexOf(candidateTags[i].toUpperCase());
            if (idx >= 0 && (matchStart < 0 || idx < matchStart)) {
                matchStart = idx;
                matchLen = candidateTags[i].length();
            }
        }
        if (matchStart < 0) {
            return "";
        }

        int contentStart = matchStart + matchLen;
        // Skip optional colon or whitespace right after tag
        while (contentStart < text.length()
                && (text.charAt(contentStart) == ':' || text.charAt(contentStart) == ' '
                || text.charAt(contentStart) == '\t' || text.charAt(contentStart) == '\n')) {
            contentStart++;
        }

        // Find the next bracketed uppercase tag (e.g., [DIETARY])
        int end = text.length();
        int searchFrom = contentStart;
        while (searchFrom < text.length()) {
            int open = text.indexOf('[', searchFrom);
            if (open < 0) {
                break;
            }
            int close = text.indexOf(']', open + 1);
            if (close > open + 2 && close - open <= 32) {
                String tagCandidate = text.substring(open + 1, close);
                if (isAllTagChars(tagCandidate)) {
                    end = open;
                    break;
                }
            }
            searchFrom = open + 1;
        }
        return text.substring(contentStart, end).trim();
    }

    private static boolean isAllTagChars(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean ok = (c >= 'A' && c <= 'Z') || c == '_' || c == ' ';
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    protected static boolean containsUrgentKeyword(String text) {
        if (text == null || text.trim().isEmpty()) {
            return false;
        }
        String lower = text.toLowerCase();
        for (int i = 0; i < URGENT_KEYWORDS.length; i++) {
            if (lower.contains(URGENT_KEYWORDS[i])) {
                return true;
            }
        }
        return false;
    }

    /** Strips stray markdown formatting (** or ##) for clean Swing display. */
    protected static String cleanPlainText(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("**", "").replace("###", "").replace("##", "").trim();
    }
}
