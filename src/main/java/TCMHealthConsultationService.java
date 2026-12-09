/**
 * Text-based AI Health Consultation service (Category B: AI Health Consultation).
 *
 * Defines the 9-question optional wellness questionnaire using plain arrays
 * (zero Java Collections), validates that at least one answer or free-text
 * symptom description was supplied, calls the AI via AIHelper.askWithSystem(),
 * and supports a clearly-labelled Demo/Mock fallback mode.
 */
public class TCMHealthConsultationService extends TCMAnalysisService {

    /** Label shown as the default unselected option so no question is mandatory. */
    public static final String SKIP_OPTION = "-- Skip / Prefer not to answer --";

    /** The 9 patient-friendly wellness questionnaire prompts. */
    public static final String[] QUESTIONS = {
            "1. What symptoms are you currently experiencing?",
            "2. How would you describe your energy level?",
            "3. How is your sleep quality?",
            "4. Do you experience bloating or digestive discomfort?",
            "5. Do you often feel cold or hot?",
            "6. How is your appetite?",
            "7. Do you experience headaches or dizziness?",
            "8. How often do you exercise?",
            "9. How would you describe your stress level?"
    };

    /** Simple selectable answers for each of the 9 questions (plain 2D array). */
    public static final String[][] QUESTION_OPTIONS = {
            {SKIP_OPTION, "No particular symptoms (general check-in)", "Mild fatigue or tiredness",
                    "Cough, sore throat, or mild congestion", "Digestive discomfort or bloating",
                    "Body aches or stiffness", "Feeling anxious, restless, or low mood",
                    "Multiple symptoms (described below)"},
            {SKIP_OPTION, "High / energetic", "Normal / steady", "Low / easily tired",
                    "Very fatigued most of the day"},
            {SKIP_OPTION, "Good and restful", "Light or easily woken", "Difficulty falling asleep",
                    "Poor / waking tired"},
            {SKIP_OPTION, "None", "Occasional mild bloating", "Frequent bloating or discomfort",
                    "Noticeable digestive upset"},
            {SKIP_OPTION, "Generally comfortable / balanced", "Often feel cold (cold hands/feet)",
                    "Often feel warm or flushed", "Alternating cold and warm sensations"},
            {SKIP_OPTION, "Good / normal", "Slightly reduced", "Very poor appetite",
                    "Increased or irregular cravings"},
            {SKIP_OPTION, "None", "Occasional mild headaches", "Frequent headaches",
                    "Occasional dizziness", "Both headaches and dizziness"},
            {SKIP_OPTION, "Daily", "3-5 times a week", "1-2 times a week",
                    "Rarely", "Not currently exercising"},
            {SKIP_OPTION, "Low / relaxed", "Moderate / manageable", "High", "Very high / overwhelmed"}
    };

    public TCMHealthConsultationService(AIHelper aiHelper) {
        super(aiHelper);
    }

    /**
     * Combines the patient's optional questionnaire answers and free-text input
     * into a readable summary string. Returns empty string if nothing was entered.
     */
    public String formatPatientResponses(String[] answers, String additionalSymptoms) {
        StringBuilder sb = new StringBuilder();
        if (answers != null) {
            int len = Math.min(answers.length, QUESTIONS.length);
            for (int i = 0; i < len; i++) {
                String ans = answers[i];
                if (ans != null && !ans.trim().isEmpty() && !SKIP_OPTION.equals(ans.trim())) {
                    sb.append("- ").append(QUESTIONS[i]).append(" ").append(ans.trim()).append("\n");
                }
            }
        }
        if (additionalSymptoms != null && !additionalSymptoms.trim().isEmpty()) {
            sb.append("- Additional details: ").append(additionalSymptoms.trim()).append("\n");
        }
        return sb.toString().trim();
    }

    /**
     * Runs an AI Health Consultation based on the patient's optional answers and notes.
     * Does NOT require every question to be answered — at least one response or
     * free-text note is sufficient.
     */
    public TCMAssessmentResult runConsultation(String patientId,
                                               String[] answers,
                                               String additionalSymptoms,
                                               boolean useDemoMode)
            throws InvalidInputException, TCMAnalysisException {
        String formattedInput = formatPatientResponses(answers, additionalSymptoms);
        if (formattedInput.isEmpty()) {
            throw new InvalidInputException(
                    "Please answer at least one question or describe your symptoms before analysing.");
        }

        if (useDemoMode) {
            return buildDemoConsultationResult(answers, additionalSymptoms, formattedInput);
        }

        String prompt = buildConsultationPrompt(formattedInput);
        try {
            String rawReply = aiHelper.askWithSystem(BASE_SYSTEM_PROMPT, prompt);
            aiHelper.logReply(patientId, "[TCM-CONSULTATION] " + formattedInput, rawReply);
            return parseStructuredResponse(TCMAssessmentType.CONSULTATION, rawReply, formattedInput, false);
        } catch (AIServiceException e) {
            throw new TCMAnalysisException(
                    "Live AI consultation failed: " + e.getMessage()
                    + ". Check your network connection and API key configuration, or switch to Demo Mode.");
        }
    }

    /** Generates a tailored, clearly-labelled Demo/Mock consultation result. */
    public TCMAssessmentResult buildDemoConsultationResult(String[] answers,
                                                           String additionalSymptoms,
                                                           String formattedInput) {
        String lower = formattedInput.toLowerCase();
        String obs = "[DEMO / MOCK MODE - Simulated Demonstration Result, Not Live AI]\n"
                + "Summary of what you shared:\n" + formattedInput;

        StringBuilder interp = new StringBuilder();
        interp.append("From a preliminary Traditional Chinese Medicine (TCM) wellness perspective ");
        interp.append("(not a confirmed medical diagnosis):\n");
        boolean addedSpecific = false;
        if (lower.contains("cold") || lower.contains("fatigued") || lower.contains("low / easily tired")) {
            interp.append("- Feeling cold or low in energy is traditionally discussed in TCM as a sign ")
                    .append("that your body may benefit from gentle warmth, steady rest, and nourishing warm meals.\n");
            addedSpecific = true;
        }
        if (lower.contains("warm") || lower.contains("flushed") || lower.contains("sore throat")) {
            interp.append("- Feeling warm or having throat dryness is traditionally associated in TCM with ")
                    .append("mild internal warmth, where soothing hydration and lighter meals are often favoured.\n");
            addedSpecific = true;
        }
        if (lower.contains("bloating") || lower.contains("digestive") || lower.contains("poor appetite")) {
            interp.append("- Digestive discomfort or reduced appetite is traditionally linked in TCM with ")
                    .append("digestive balance (Spleen/Stomach harmony), favouring regular, easily digestible meals.\n");
            addedSpecific = true;
        }
        if (lower.contains("sleep") || lower.contains("stress") || lower.contains("anxious") || lower.contains("high")) {
            interp.append("- Disrupted sleep or elevated stress is traditionally viewed in TCM as unsettled ")
                    .append("calmness, where gentle evening wind-down routines and breathing exercises may help.\n");
            addedSpecific = true;
        }
        if (!addedSpecific) {
            interp.append("- Your responses suggest a general wellness check-in. Traditional Chinese Medicine ")
                    .append("emphasises daily rhythm, balanced nutrition, calm sleep, and moderate movement.\n");
        }
        interp.append("Note: This is a simulated demonstration result. Configure a live AI API key for ")
                .append("full AI-powered consultation responses.");

        String diet = "- Choose balanced meals with cooked vegetables, whole grains, and gentle sources of protein.\n"
                + "- Drink warm or room-temperature water steadily across the day.\n"
                + "- Eat meals at regular times and avoid very heavy, greasy, or late-night eating.";
        String life = "- Aim for a consistent bedtime and a screen-free wind-down 30 minutes before sleep.\n"
                + "- Include gentle daily movement such as stretching, Tai Chi, or a comfortable walk.\n"
                + "- Take short pauses during the day for slow, deep breathing to ease stress.";
        String wellness = "- Keep track of how your energy, sleep, and comfort change from week to week.\n"
                + "- Continue following your Wivo medication schedule exactly as prescribed by your healthcare provider.\n"
                + "- Do not start herbal formulas or supplements without checking with your doctor or pharmacist first.";
        String warnings = "Please consult a qualified healthcare professional if symptoms persist for more than "
                + "a few days, worsen, or interfere with daily life. Seek urgent medical care immediately for "
                + "chest pain, difficulty breathing, severe dizziness/fainting, high fever, or sudden severe headaches.";

        if (containsUrgentKeyword(formattedInput)) {
            warnings = "URGENT NOTICE: Your description includes symptoms that may require prompt or urgent "
                    + "medical evaluation. Please contact a healthcare professional or emergency services right away.\n\n"
                    + warnings;
        }

        return new TCMAssessmentResult(
                TCMAssessmentType.CONSULTATION,
                obs,
                interp.toString().trim(),
                diet,
                life,
                wellness,
                warnings,
                TCMAssessmentResult.STANDARD_DISCLAIMER,
                true
        );
    }

    private String buildConsultationPrompt(String formattedInput) {
        StringBuilder sb = new StringBuilder();
        sb.append("Task: Provide a preliminary, patient-friendly Traditional Chinese Medicine (TCM) ")
                .append("inspired wellness consultation based ONLY on the patient's self-reported responses below.\n\n")
                .append("Patient's reported information:\n")
                .append(formattedInput).append("\n\n")
                .append("SAFETY REMINDERS:\n")
                .append("- Do NOT present a TCM pattern interpretation as a confirmed medical diagnosis.\n")
                .append("- Do NOT prescribe medication, supplements, or herbal formulas.\n")
                .append("- Do NOT advise changing or stopping existing prescribed medications.\n")
                .append("- Use simple, warm, easy-to-read language suitable for elderly patients.\n\n")
                .append("Return your answer using EXACTLY these tags:\n")
                .append("[OBSERVATIONS]\n(Brief Symptom Summary reflecting ONLY what the patient reported.)\n")
                .append("[INTERPRETATION]\n(Possible TCM perspectives with clear uncertainty and plain language.)\n")
                .append("[DIETARY]\n(General balanced dietary suggestions in short bullet points.)\n")
                .append("[LIFESTYLE]\n(Practical adjustments for sleep, exercise, hydration, and daily routines.)\n")
                .append("[WELLNESS]\n(Achievable everyday well-being recommendations.)\n")
                .append("[WARNING_SIGNS]\n(Symptoms or warning signs that require professional or urgent medical attention.)\n")
                .append("[DISCLAIMER]\n(Short clear statement that this is not a medical diagnosis or prescription.)");
        return sb.toString();
    }
}
