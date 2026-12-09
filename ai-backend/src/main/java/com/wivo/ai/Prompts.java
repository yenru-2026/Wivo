package com.wivo.ai;

/**
 * All Wivo AI prompts, EXACTLY as they exist in the Wivo Swing application
 * (PillBoxController.getAISummaryText / getWeeklyReportText->getWeeklyTip /
 * buildObservationPrompt), so the backend preserves the intended behaviour
 * and the five TCM safety rules verbatim.
 */
final class Prompts {

    private Prompts() { }

    /** Weekly adherence tip (was AIHelper.getWeeklyTip). */
    static String weeklyTip(int taken, int missed, int skipped) {
        return "A patient took " + taken + " doses, missed " + missed
                + ", and skipped " + skipped + " this week. Give one short encouraging tip "
                + "to improve adherence in one plain sentence.";
    }

    /** Weekly caregiver summary (was PillBoxController.getAISummaryText). */
    static String weeklySummary(String patientName, int taken, int missed, int skipped) {
        return "Patient " + patientName + " had " + taken + " taken, " + missed
                + " missed, and " + skipped + " skipped doses this week. "
                + "Give a short 2-sentence summary for their caregiver with a practical reminder tip. "
                + "Do not give medical dosage advice. Use plain text.";
    }

    /**
     * TCM health image observation (was PillBoxController.buildObservationPrompt).
     * The FIVE SAFETY RULES are preserved verbatim: visible characteristics
     * only, no diagnosis, no personal-characteristics inference, lighting
     * limitations, no false reassurance + professional assessment.
     */
    static String tcmObservation(String category, String notes) {
        String focus;
        if (category.equals("FACE")) {
            focus = "the apparent skin colour of the face and visible surface appearance "
                    + "(for example whether the skin looks even, dry or oily)";
        } else if (category.equals("TONGUE")) {
            focus = "the visible colour of the tongue, any coating, and surface texture";
        } else if (category.equals("HANDS")) {
            focus = "the visible skin appearance of the hands (texture, moisture, visible marks)";
        } else if (category.equals("FINGERNAILS")) {
            focus = "the visible colour of the nails and their surface characteristics "
                    + "(shape, ridges, smoothness)";
        } else {
            focus = "the visible surface characteristics of the photographed area";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("You are looking at a photograph of a patient's ").append(category.toLowerCase())
                .append(" uploaded to a medication reminder app for general wellness tracking. ")
                .append("Describe ").append(focus).append(". ");
        if (notes != null && !notes.isEmpty() && !notes.equals("-")) {
            sb.append("The patient added these notes: \"").append(notes)
                    .append("\". Take the notes into account only as context. ");
        }
        sb.append("\n\nSTRICT RULES you must follow:\n")
                .append("1. Describe only VISIBLE characteristics in the photo. Do NOT diagnose "
                        + "any disease or condition. Never claim that pallor proves anaemia, or "
                        + "that nail appearance proves a nutritional deficiency, or anything similar.\n")
                .append("2. Do NOT infer or mention ethnicity, identity, age or any personal "
                        + "characteristics of the person.\n")
                .append("3. Explain that lighting, camera quality and image conditions can "
                        + "affect what is visible, so the observations may not be accurate.\n")
                .append("4. Do NOT give false reassurance. If something looks unusual or "
                        + "changed, say so neutrally and recommend professional medical "
                        + "assessment by a doctor.\n")
                .append("5. Structure the answer in two short sections, clearly separated: "
                        + "'Visible observations:' then 'Limitations and advice:'. Plain text only.");
        return sb.toString();
    }
}
