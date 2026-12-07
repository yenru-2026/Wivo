import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * The only class that talks to the AI service. Text requests go through
 * ask(); image (vision) requests go through askImage().
 * Owner: Member 4 (AI, logs and reports).
 *
 * Reads API_KEY, API_URL, MODEL and (optionally) VISION_MODEL from
 * config.txt (never commit the real file). MODEL stays the text model for
 * weekly reports; VISION_MODEL defaults to qwen/qwen3.8-27b and is used
 * only by askImage().
 * The request and reply layout follows the common "chat completions" style.
 * Compare it with the ILMUCode guide and adjust the body and extractContent()
 * if different.
 */
public class AIHelper {

    private String apiKey = "";
    private String apiUrl = "";
    private String model = "";
    private String visionModel = "";

    /** Reads config.txt. Throws AIServiceException if the file or key is missing. */
    private void loadConfig() throws AIServiceException {
        try (BufferedReader br = new BufferedReader(new FileReader("config.txt"))) {
            String line;
            while ((line = br.readLine()) != null) {
                int eq = line.indexOf('=');
                if (eq < 0) continue;
                String key = line.substring(0, eq).trim();
                String value = line.substring(eq + 1).trim();
                if (key.equals("API_KEY")) apiKey = value;
                else if (key.equals("API_URL")) apiUrl = value;
                else if (key.equals("MODEL")) model = value;
                else if (key.equals("VISION_MODEL")) visionModel = value;
            }
        } catch (IOException e) {
            throw new AIServiceException("config.txt not found");
        }
        if (apiKey.isEmpty() || apiKey.equals("your_key_here") || apiUrl.isEmpty()) {
            throw new AIServiceException("API key or URL not set in config.txt");
        }
        // Default only when the key is absent, so the vision model stays
        // configurable via config.txt without code changes.
        if (visionModel.isEmpty()) {
            visionModel = "qwen/qwen3.8-27b";
        }
    }

    /** Sends the prompt to the AI and returns the reply text. */
    public String ask(String prompt) throws AIServiceException {
        loadConfig();
        String body = "{\"model\":\"" + model + "\",\"messages\":[{\"role\":\"user\","
                + "\"content\":\"" + escape(prompt) + "\"}]}";
        return postAndExtract(body);
    }

    /**
     * Sends an image plus a text prompt to the VISION model and returns the
     * reply text. The image is sent in the OpenAI-compatible multimodal
     * format: the message content is an ARRAY of parts - a text part and an
     * image_url part whose url is a Base64 data URL ("data:image/jpeg;base64,...").
     * The image is never sent as plain text.
     *
     * @param prompt      the safety/observation prompt (category + notes)
     * @param imageBase64 the image bytes, already Base64-encoded (no prefix)
     * @param mimeType    "image/jpeg" or "image/png"
     */
    public String askImage(String prompt, String imageBase64, String mimeType)
            throws AIServiceException {
        loadConfig();
        String body = "{\"model\":\"" + visionModel + "\",\"messages\":[{\"role\":\"user\","
                + "\"content\":["
                + "{\"type\":\"text\",\"text\":\"" + escape(prompt) + "\"},"
                + "{\"type\":\"image_url\",\"image_url\":{\"url\":\"data:" + mimeType
                + ";base64," + imageBase64 + "\"}}"
                + "]}]}";
        return postAndExtract(body);
    }

    // ---------- shared request plumbing (used by ask and askImage) ----------

    /** Posts the JSON body to the configured endpoint and extracts the reply
     *  text. Shared by every AI request so HTTP handling, timeouts and error
     *  handling exist exactly once. */
    private String postAndExtract(String body) throws AIServiceException {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(apiUrl).openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(30000);
            conn.setDoOutput(true);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes("UTF-8"));
            }

            int code = conn.getResponseCode();
            InputStream in = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            StringBuilder sb = new StringBuilder();
            if (in != null) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }
            }
            if (code < 200 || code >= 300) {
                throw new AIServiceException("AI service returned error " + code);
            }
            return extractContent(sb.toString());
        } catch (IOException e) {
            throw new AIServiceException("cannot reach the AI service");
        }
    }

    /** Saves a reply shown to a user in logs/ai_log.txt (timestamp|patientId|prompt|reply). */
    public void logReply(String patientId, String prompt, String reply) {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        String line = time + "|" + patientId + "|" + clean(prompt) + "|" + clean(reply);
        new File("logs").mkdirs();
        try (FileWriter fw = new FileWriter("logs/ai_log.txt", true)) {
            fw.write(line + System.lineSeparator());
        } catch (IOException e) {
            System.out.println("Could not write ai_log.txt.");
        }
    }

    /** Removes '|' and line breaks so each log record stays on one line. */
    private String clean(String s) {
        return s.replace("|", " ").replace("\r", " ").replace("\n", " ");
    }

    /** Makes text safe to place inside a JSON string. */
    private String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "").replace("\t", " ");
    }

    /** Finds the first "content":"..." in the reply and returns the text inside. */
    private String extractContent(String json) throws AIServiceException {
        int idx = json.indexOf("\"content\"");
        if (idx < 0) throw new AIServiceException("unexpected reply from AI");
        int colon = json.indexOf(':', idx);
        int start = (colon < 0) ? -1 : json.indexOf('"', colon + 1);
        if (start < 0) throw new AIServiceException("unexpected reply from AI");
        StringBuilder out = new StringBuilder();
        for (int i = start + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                char n = json.charAt(++i);
                if (n == 'n') out.append('\n');
                else out.append(n);
            } else if (c == '"') {
                return out.toString();
            } else {
                out.append(c);
            }
        }
        throw new AIServiceException("unexpected reply from AI");
    }

    public String getMissedDoseAdvice(String patientId, String medName, int hoursLate) throws AIServiceException {
        String prompt = "I am taking " + medName + " and missed my dose by " + hoursLate
                + " hours. Should I take it now or wait for the next dose? "
                + "Answer in one short plain sentence without formatting.";
        String reply = ask(prompt);
        logReply(patientId, prompt, reply);
        return reply;
    }

    public String getFoodWarning(String patientId, String medName) throws AIServiceException {
        String prompt = "List up to 3 foods or drinks to avoid when taking " + medName
                + ". Reply as a short comma-separated list, or 'None'.";
        String reply = ask(prompt);
        logReply(patientId, prompt, reply);
        return reply;
    }

    public String getWeeklyTip(String patientId, int taken, int missed, int skipped) throws AIServiceException {
        String prompt = "A patient took " + taken + " doses, missed " + missed
                + ", and skipped " + skipped + " this week. Give one short encouraging tip "
                + "to improve adherence in one plain sentence.";
        String reply = ask(prompt);
        logReply(patientId, prompt, reply);
        return reply;
    }
}
