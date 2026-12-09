import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import javax.imageio.ImageIO;

/**
 * Vision-based AI analysis service for the three Category A assessments:
 *   1. Tongue Analysis
 *   2. Facial Complexion Analysis
 *   3. Wound Assessment
 *
 * Uses separate, task-specific prompts for each assessment type, encodes
 * validated images as Base64 data URLs via AIHelper.askImageWithSystem(),
 * logs replies via AIHelper.logReply(), and provides a clearly-labelled
 * Demo/Mock fallback mode when requested or when the live API is unavailable.
 *
 * Uses no Java Collections.
 */
public class TCMImageAnalysisService extends TCMAnalysisService {

    /** Resize very large photos down to max 1024px edge before sending to AI. */
    private static final int MAX_AI_IMAGE_EDGE = 1024;

    public TCMImageAnalysisService(AIHelper aiHelper) {
        super(aiHelper);
    }

    /**
     * Runs AI visual analysis for the given assessment type and validated image.
     *
     * @param patientId      logged-in patient id (for AI logging)
     * @param type           TONGUE, FACE, or WOUND
     * @param imageRecord    validated uploaded image
     * @param patientNotes   optional symptoms/notes typed by the patient
     * @param useDemoMode    true to run clearly-labelled Demo/Mock mode directly
     */
    public TCMAssessmentResult analyseImage(String patientId,
                                            TCMAssessmentType type,
                                            TCMImageRecord imageRecord,
                                            String patientNotes,
                                            boolean useDemoMode)
            throws InvalidTCMImageException, TCMAnalysisException {
        if (type == null || !type.isImageBased()) {
            throw new InvalidTCMImageException("Invalid image assessment type.");
        }
        if (imageRecord == null || imageRecord.getImage() == null) {
            throw new InvalidTCMImageException("Please upload a valid JPG, JPEG, or PNG image first.");
        }

        if (useDemoMode) {
            return buildDemoImageResult(type, imageRecord, patientNotes);
        }

        String prompt = buildPromptForType(type, imageRecord, patientNotes);
        String base64 = encodeImageBase64(imageRecord);
        String mimeType = imageRecord.getMimeType();

        try {
            String rawReply = aiHelper.askImageWithSystem(BASE_SYSTEM_PROMPT, prompt, base64, mimeType);
            aiHelper.logReply(patientId, "[TCM-" + type.getCode() + "] " + promptSummary(patientNotes), rawReply);
            return parseStructuredResponse(type, rawReply, patientNotes, false);
        } catch (AIServiceException e) {
            throw new TCMAnalysisException(
                    "Live AI vision analysis failed: " + e.getMessage()
                    + ". Check your network connection and API key configuration, or switch to Demo Mode.");
        }
    }

    /** Produces a clearly-labelled Demo/Mock demonstration result when live AI is unavailable. */
    public TCMAssessmentResult buildDemoImageResult(TCMAssessmentType type,
                                                    TCMImageRecord imageRecord,
                                                    String patientNotes) {
        String qualityNote = imageRecord.hasQualityWarning()
                ? " Image quality note: " + imageRecord.getQualityWarning()
                : " Image lighting and resolution (" + imageRecord.getSummaryMeta()
                  + ") appear adequate for demonstration.";
        String notesContext = (patientNotes == null || patientNotes.trim().isEmpty())
                ? "No additional symptom notes were provided."
                : "Patient reported notes: \"" + patientNotes.trim() + "\".";
        String toneHint = inspectDemoColourHint(imageRecord.getImage());

        if (type == TCMAssessmentType.TONGUE) {
            String obs = "[DEMO / MOCK MODE - Simulated Demonstration Result, Not Live AI]\n"
                    + "Sample visual check on your uploaded tongue photo (" + imageRecord.getSummaryMeta() + "). "
                    + toneHint + qualityNote + "\n" + notesContext
                    + "\nNote: Connect a vision-capable AI API key (WIVO_AI_API_KEY or config.txt) "
                    + "for real AI tongue observation of colour, coating thickness, teeth marks, and cracks.";
            String interp = "In Traditional Chinese Medicine (TCM) observation principles, "
                    + "practitioners traditionally look at tongue body colour (pale, pink, red, or purple), "
                    + "coating colour and thickness (thin white, thick white, or yellow), and tongue edges "
                    + "(swelling or teeth marks) as general indicators of internal balance such as warmth, "
                    + "fluid balance, or digestion. This is a traditional perspective only and NOT a medical diagnosis.";
            String diet = "- Enjoy warm, balanced meals with fresh vegetables, lean proteins, and whole grains.\n"
                    + "- Sip warm water steadily throughout the day to stay well hydrated.\n"
                    + "- Limit overly greasy, heavily fried, or very sugary foods if you notice a heavy coating.";
            String life = "- Maintain consistent sleep and wake times (aiming for 7-8 hours of rest).\n"
                    + "- Practise gentle daily oral hygiene, including gently brushing the tongue surface.\n"
                    + "- Include light daily movement such as a 20-30 minute walk.";
            String wellness = "- Take tongue photos in natural daylight before eating or drinking coloured beverages "
                    + "(such as coffee or tea) for more consistent personal wellness tracking.\n"
                    + "- Continue taking all prescribed Wivo medications exactly as directed by your doctor.";
            String warnings = "Consult a doctor or dentist if you notice persistent tongue pain, ulcers lasting "
                    + "more than 2 weeks, sudden swelling, bleeding, unexplained white/red patches that do not "
                    + "wipe away, or difficulty swallowing.";
            return finalizeDemoResult(type, obs, interp, diet, life, wellness, warnings, patientNotes);
        }

        if (type == TCMAssessmentType.FACE) {
            String obs = "[DEMO / MOCK MODE - Simulated Demonstration Result, Not Live AI]\n"
                    + "Sample visual check on your uploaded facial photo (" + imageRecord.getSummaryMeta() + "). "
                    + toneHint + qualityNote + "\n" + notesContext
                    + "\nNote: Lighting, natural skin tone, camera white balance, and cosmetics strongly influence "
                    + "apparent complexion. Configure a vision AI API key for live facial observation.";
            String interp = "In Traditional Chinese Medicine facial observation, a bright, even complexion "
                    + "is traditionally linked with steady rest and vitality, whereas temporary dullness, dryness, "
                    + "or under-eye shadows are often discussed in relation to fatigue, hydration, or sleep quality. "
                    + "Facial appearance alone can NEVER diagnose anaemia, organ dysfunction, or nutritional deficiencies.";
            String diet = "- Eat colourful fruits and vegetables, adequate protein, and healthy fats.\n"
                    + "- Drink enough plain water throughout the day to support skin hydration.\n"
                    + "- Reduce very salty snacks late at night if you notice morning facial puffiness.";
            String life = "- Prioritise regular, restorative sleep and brief daytime rest breaks.\n"
                    + "- Use gentle cleansing and daily sun protection suited to your skin.\n"
                    + "- Take future photos front-facing in natural daylight without heavy filters or makeup.";
            String wellness = "- Track general energy, sleep, and hydration alongside facial observations.\n"
                    + "- Never adjust your existing Wivo medication schedule based on wellness observations.";
            String warnings = "Seek prompt medical advice if you notice sudden facial swelling, yellowing of the "
                    + "eyes or skin, severe or spreading rash, sudden facial drooping, or persistent unexplained paleness "
                    + "accompanied by dizziness or breathlessness.";
            return finalizeDemoResult(type, obs, interp, diet, life, wellness, warnings, patientNotes);
        }

        // WOUND
        String obs = "[DEMO / MOCK MODE - Simulated Demonstration Result, Not Live AI]\n"
                + "Sample visual check on your uploaded wound photo (" + imageRecord.getSummaryMeta() + "). "
                + toneHint + qualityNote + "\n" + notesContext
                + "\nNote: A photograph alone can NEVER confirm or rule out an infection or determine wound depth. "
                + "Configure a vision AI API key for live visual wound observations.";
        String concerns = "Key visual signs a clinician checks include redness spreading outward from the edges, "
                + "increasing swelling, warmth, cloudy/yellow/green discharge, darkening tissue, or worsening pain. "
                + "Because lighting and camera angles hide deeper tissue details, treat this summary as preliminary only.";
        String care = "- Wash your hands thoroughly with soap and water before and after touching near the wound.\n"
                + "- For minor surface scrapes, gently rinse with clean running water or sterile saline and cover "
                + "with a clean, dry sterile dressing.\n"
                + "- Keep the surrounding skin clean and dry, and change dressings as advised by a healthcare provider.";
        String avoid = "- Do NOT apply unverified herbal pastes, traditional remedies, toothpaste, or home ointments "
                + "directly onto an open wound.\n"
                + "- Avoid picking at scabs, scratching the area, or soaking an open wound in unclean water.\n"
                + "- Avoid harsh chemicals such as undiluted alcohol or hydrogen peroxide directly inside open wounds "
                + "unless specifically instructed by a clinician.";
        String monitoring = "- You may save dated photos in Wivo History to help show changes to your doctor.\n"
                + "- Visual photo comparison is for record-keeping only and is NOT a substitute for medical follow-up.";
        String warnings = "Seek URGENT medical care immediately for uncontrolled bleeding, rapidly spreading redness, "
                + "severe or worsening pain, fever or chills, significant swelling, foul-smelling discharge or pus, "
                + "deep/gaping wounds, or wounds in people with diabetes or poor circulation.";
        return finalizeDemoResult(type, obs, concerns, care, avoid, monitoring, warnings, patientNotes);
    }

    private TCMAssessmentResult finalizeDemoResult(TCMAssessmentType type, String obs, String interp,
                                                   String diet, String life, String wellness,
                                                   String warnings, String patientNotes) {
        if (containsUrgentKeyword(patientNotes)) {
            warnings = "URGENT NOTICE: Based on the symptoms you described, please seek prompt professional "
                    + "or emergency medical care.\n\n" + warnings;
        }
        return new TCMAssessmentResult(
                type, obs, interp, diet, life, wellness, warnings,
                TCMAssessmentResult.STANDARD_DISCLAIMER, true
        );
    }

    // ---------- dedicated per-assessment vision prompts ----------

    private String buildPromptForType(TCMAssessmentType type,
                                      TCMImageRecord img,
                                      String patientNotes) {
        if (type == TCMAssessmentType.TONGUE) {
            return buildTonguePrompt(img, patientNotes);
        }
        if (type == TCMAssessmentType.FACE) {
            return buildFacePrompt(img, patientNotes);
        }
        return buildWoundPrompt(img, patientNotes);
    }

    private String buildTonguePrompt(TCMImageRecord img, String patientNotes) {
        StringBuilder sb = new StringBuilder();
        sb.append("Task: Perform a preliminary Traditional Chinese Medicine (TCM) visual tongue observation ")
                .append("on this uploaded photograph.\n\n")
                .append("Examine ONLY what is clearly visible:\n")
                .append("1. Tongue colour: pale, pink, red, or purple/darker appearance.\n")
                .append("2. Tongue coating: white or yellow, thick or thin, even or uneven.\n")
                .append("3. Tongue shape: visible swelling, teeth marks along the edges, or thin/narrow appearance.\n")
                .append("4. Other visible features: cracks, unusual spots, or notable surface texture.\n")
                .append("If the image is blurry, dark, or does not clearly show a tongue, state that honestly and ")
                .append("do NOT invent observations.\n\n");
        appendNotesAndQuality(sb, img, patientNotes);
        sb.append("SAFETY REMINDER: Never claim tongue appearance diagnoses a disease or proves internal organ ")
                .append("conditions. Label TCM ideas clearly as traditional perspectives only.\n\n")
                .append("Return your answer using EXACTLY these tags:\n")
                .append("[OBSERVATIONS]\n(Describe only what is visibly seen in the photo, plus lighting/clarity limits.)\n")
                .append("[INTERPRETATION]\n(Possible TCM-inspired perspectives framed with clear uncertainty.)\n")
                .append("[DIETARY]\n(General, balanced dietary habits in simple bullet points.)\n")
                .append("[LIFESTYLE]\n(Practical hydration, sleep, and daily routine recommendations.)\n")
                .append("[WELLNESS]\n(General everyday well-being tips without altering prescribed medicines.)\n")
                .append("[WARNING_SIGNS]\n(Symptoms or signs that require professional medical assessment.)\n")
                .append("[DISCLAIMER]\n(Short clear statement that this is not a medical diagnosis.)");
        return sb.toString();
    }

    private String buildFacePrompt(TCMImageRecord img, String patientNotes) {
        StringBuilder sb = new StringBuilder();
        sb.append("Task: Perform a preliminary Traditional Chinese Medicine facial complexion observation ")
                .append("on this uploaded photograph.\n\n")
                .append("Examine ONLY what is clearly visible, accounting for natural skin tone, lighting, camera ")
                .append("quality, and individual differences:\n")
                .append("1. Facial complexion: pale, reddish, yellowish, ")
                .append("darker/dull, or normal-looking complexion.\n")
                .append("2. Skin condition: visible dryness, oiliness, redness/irritation, uneven appearance, blemishes.\n")
                .append("3. Other facial characteristics: dark circles around the eyes, visible facial puffiness, ")
                .append("or other noticeable surface changes.\n")
                .append("If the image is too dark, blurry, filtered, or unsuitable for meaningful observation, ")
                .append("inform the patient kindly and do NOT invent observations.\n\n");
        appendNotesAndQuality(sb, img, patientNotes);
        sb.append("SAFETY REMINDER: Never diagnose diseases, internal organ dysfunction, anaemia, or nutritional ")
                .append("deficiencies from facial appearance. Never infer ethnicity, age, or identity.\n\n")
                .append("Return your answer using EXACTLY these tags:\n")
                .append("[OBSERVATIONS]\n(Describe visible facial and complexion features + lighting/image-quality note.)\n")
                .append("[INTERPRETATION]\n(Possible traditional TCM observation perspectives with clear uncertainty.)\n")
                .append("[DIETARY]\n(General healthy eating suggestions in simple bullet points.)\n")
                .append("[LIFESTYLE]\n(Practical sleep, hydration, and gentle skincare habits.)\n")
                .append("[WELLNESS]\n(Practical everyday well-being advice.)\n")
                .append("[WARNING_SIGNS]\n(Concerning visible changes that require professional medical assessment.)\n")
                .append("[DISCLAIMER]\n(Short clear statement that this is not a medical diagnosis.)");
        return sb.toString();
    }

    private String buildWoundPrompt(TCMImageRecord img, String patientNotes) {
        StringBuilder sb = new StringBuilder();
        sb.append("Task: Perform a preliminary, safety-first visual wound observation on this photograph.\n\n")
                .append("Examine ONLY what is clearly visible:\n")
                .append("1. Redness around the wound.\n")
                .append("2. Visible swelling.\n")
                .append("3. General wound appearance and approximate size (only if reasonably assessable).\n")
                .append("4. Visible discharge or moisture.\n")
                .append("5. Surrounding skin condition and other noticeable changes.\n")
                .append("If the photo is blurry, dark, or does not clearly show a wound, say so clearly and do NOT invent details.\n\n");
        appendNotesAndQuality(sb, img, patientNotes);
        sb.append("CRITICAL WOUND SAFETY RULES:\n")
                .append("- Never claim a photo confirms or rules out an infection or determines exact wound severity.\n")
                .append("- NEVER recommend unverified herbal treatments or applying traditional remedies directly to open wounds.\n")
                .append("- If signs suggest possible infection or serious injury, advise prompt professional medical care.\n")
                .append("- For urgent signs (rapidly spreading redness, severe pain, fever, significant swelling, ")
                .append("uncontrolled bleeding), advise urgent/emergency medical care.\n\n")
                .append("Return your answer using EXACTLY these tags:\n")
                .append("[OBSERVATIONS]\n(Describe visible wound characteristics and any image clarity limitations.)\n")
                .append("[POTENTIAL_CONCERNS]\n(Highlight possible visible warning signs neutrally without diagnosing.)\n")
                .append("[WOUND_CARE]\n(General, safe, standard wound-care hygiene information.)\n")
                .append("[THINGS_TO_AVOID]\n(Practices that may worsen the wound, including avoiding applying unverified herbal remedies to open wounds.)\n")
                .append("[WELLNESS]\n(Safe monitoring advice, noting photo checks never replace clinical follow-up.)\n")
                .append("[WARNING_SIGNS]\n(Clear list of when to seek prompt or urgent/emergency medical attention.)\n")
                .append("[DISCLAIMER]\n(Short clear statement that photo analysis cannot rule out infection or replace a doctor.)");
        return sb.toString();
    }

    private static void appendNotesAndQuality(StringBuilder sb, TCMImageRecord img, String patientNotes) {
        if (patientNotes != null && !patientNotes.trim().isEmpty()) {
            sb.append("Patient's reported notes/symptoms (treat as patient-reported context, separate from ")
                    .append("visual observation): \"").append(patientNotes.trim()).append("\"\n\n");
        }
        if (img.hasQualityWarning()) {
            sb.append("Automated photo quality check noticed: ").append(img.getQualityWarning())
                    .append(" Mention lighting or image clarity limitations to the patient.\n\n");
        }
    }

    // ---------- image encoding & basic visual inspection helpers ----------

    private String encodeImageBase64(TCMImageRecord record) throws InvalidTCMImageException {
        BufferedImage src = record.getImage();
        BufferedImage toSend = resizeIfNeeded(src, MAX_AI_IMAGE_EDGE);
        String format = "png".equalsIgnoreCase(record.getExtension()) ? "png" : "jpeg";
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            boolean ok = ImageIO.write(toSend, format, baos);
            if (!ok || baos.size() == 0) {
                throw new InvalidTCMImageException("Could not encode uploaded image for AI analysis.");
            }
            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (IOException e) {
            throw new InvalidTCMImageException("Failed to prepare image for AI upload: " + e.getMessage());
        }
    }

    private static BufferedImage resizeIfNeeded(BufferedImage src, int maxEdge) {
        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= maxEdge && h <= maxEdge) {
            return src;
        }
        double scale = (w >= h) ? ((double) maxEdge / w) : ((double) maxEdge / h);
        int nw = Math.max(1, (int) Math.round(w * scale));
        int nh = Math.max(1, (int) Math.round(h * scale));
        BufferedImage scaled = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, nw, nh, null);
        g.dispose();
        return scaled;
    }

    /** Basic lighting/colour summary used ONLY inside Demo Mode so the demo reflects the uploaded file. */
    private static String inspectDemoColourHint(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        int cx0 = w / 4;
        int cy0 = h / 4;
        int cx1 = Math.max(cx0 + 1, (3 * w) / 4);
        int cy1 = Math.max(cy0 + 1, (3 * h) / 4);
        long rSum = 0;
        long gSum = 0;
        long bSum = 0;
        long count = 0;
        int stepX = Math.max(1, (cx1 - cx0) / 32);
        int stepY = Math.max(1, (cy1 - cy0) / 32);
        for (int y = cy0; y < cy1; y += stepY) {
            for (int x = cx0; x < cx1; x += stepX) {
                Color c = new Color(img.getRGB(x, y));
                rSum += c.getRed();
                gSum += c.getGreen();
                bSum += c.getBlue();
                count++;
            }
        }
        if (count == 0) {
            return "Image pixels could not be sampled.";
        }
        int avgR = (int) (rSum / count);
        int avgG = (int) (gSum / count);
        int avgB = (int) (bSum / count);
        int bright = (avgR + avgG + avgB) / 3;
        if (bright < 60) {
            return "Overall image lighting appears dim (avg brightness " + bright + "/255).";
        }
        if (bright > 215) {
            return "Overall image lighting appears very bright (avg brightness " + bright + "/255).";
        }
        return "Overall image lighting appears moderate (avg brightness " + bright + "/255).";
    }

    private static String promptSummary(String notes) {
        if (notes == null || notes.trim().isEmpty()) {
            return "Visual TCM assessment (no notes)";
        }
        return "Visual TCM assessment - notes: " + notes.trim();
    }
}
