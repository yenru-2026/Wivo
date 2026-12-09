import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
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

    /**
     * Reads AI configuration from environment variables first (keeps API keys
     * outside source code), then falls back to config.txt for values not set
     * in the environment. Supported environment variables:
     *   WIVO_AI_API_KEY, WIVO_AI_API_URL, WIVO_AI_MODEL, WIVO_AI_VISION_MODEL
     * Throws AIServiceException if the API key or URL is still missing.
     */
    private void loadConfig() throws AIServiceException {
        apiKey = readEnv("WIVO_AI_API_KEY");
        apiUrl = readEnv("WIVO_AI_API_URL");
        model = readEnv("WIVO_AI_MODEL");
        visionModel = readEnv("WIVO_AI_VISION_MODEL");

        File configFile = new File("config.txt");
        if (configFile.exists() && configFile.isFile()) {
            try (BufferedReader br = new BufferedReader(new FileReader(configFile))) {
                String line;
                while ((line = br.readLine()) != null) {
                    int eq = line.indexOf('=');
                    if (eq < 0) continue;
                    String key = line.substring(0, eq).trim();
                    String value = line.substring(eq + 1).trim();
                    if (key.equals("API_KEY") && apiKey.isEmpty()) apiKey = value;
                    else if (key.equals("API_URL") && apiUrl.isEmpty()) apiUrl = value;
                    else if (key.equals("MODEL") && model.isEmpty()) model = value;
                    else if (key.equals("VISION_MODEL") && visionModel.isEmpty()) visionModel = value;
                }
            } catch (IOException e) {
                if (apiKey.isEmpty() || apiUrl.isEmpty()) {
                    throw new AIServiceException("Could not read config.txt");
                }
            }
        }

        if (apiKey.isEmpty() || apiKey.equals("your_key_here") || apiUrl.isEmpty()) {
            throw new AIServiceException(
                    "AI API key or URL not configured. Set WIVO_AI_API_KEY / WIVO_AI_API_URL "
                    + "environment variables or configure config.txt.");
        }
        if (model.isEmpty()) {
            model = "openai/gpt-oss-120b";
        }
        // Default only when the key is absent, so the vision model stays
        // configurable via environment variables or config.txt without code changes.
        if (visionModel.isEmpty()) {
            visionModel = "qwen/qwen3.8-27b";
        }
    }

    private static String readEnv(String name) {
        String val = System.getenv(name);
        return val == null ? "" : val.trim();
    }

    /** Returns true if an API key and URL are currently available via env or config.txt. */
    public boolean isConfigured() {
        try {
            loadConfig();
            return true;
        } catch (AIServiceException e) {
            return false;
        }
    }

    /** Sends the prompt to the AI and returns the reply text. */
    public String ask(String prompt) throws AIServiceException {
        loadConfig();
        String body = "{\"model\":\"" + escape(model) + "\",\"messages\":[{\"role\":\"user\","
                + "\"content\":\"" + escape(prompt) + "\"}]}";
        return postAndExtract(body);
    }

    /** Sends a system + user prompt pair to the text AI model. */
    public String askWithSystem(String systemPrompt, String userPrompt) throws AIServiceException {
        loadConfig();
        String body = "{\"model\":\"" + escape(model) + "\",\"messages\":["
                + "{\"role\":\"system\",\"content\":\"" + escape(systemPrompt) + "\"},"
                + "{\"role\":\"user\",\"content\":\"" + escape(userPrompt) + "\"}"
                + "]}";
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
        String body = "{\"model\":\"" + escape(visionModel) + "\",\"messages\":[{\"role\":\"user\","
                + "\"content\":["
                + "{\"type\":\"text\",\"text\":\"" + escape(prompt) + "\"},"
                + "{\"type\":\"image_url\",\"image_url\":{\"url\":\"data:" + mimeType
                + ";base64," + imageBase64 + "\"}}"
                + "]}]}";
        return postAndExtract(body);
    }

    /** Sends a system instruction + image + user prompt to the VISION model. */
    public String askImageWithSystem(String systemPrompt, String userPrompt,
                                     String imageBase64, String mimeType)
            throws AIServiceException {
        loadConfig();
        String body = "{\"model\":\"" + escape(visionModel) + "\",\"messages\":["
                + "{\"role\":\"system\",\"content\":\"" + escape(systemPrompt) + "\"},"
                + "{\"role\":\"user\",\"content\":["
                + "{\"type\":\"text\",\"text\":\"" + escape(userPrompt) + "\"},"
                + "{\"type\":\"image_url\",\"image_url\":{\"url\":\"data:" + mimeType
                + ";base64," + imageBase64 + "\"}}"
                + "]}"
                + "]}";
        return postAndExtract(body);
    }

    // ---------- shared request plumbing (used by ask and askImage) ----------

    /** Posts the JSON body to the configured endpoint and extracts the reply
     *  text. Shared by every AI request so HTTP handling, timeouts and error
     *  handling exist exactly once. */
    private String postAndExtract(String body) throws AIServiceException {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) java.net.URI.create(apiUrl).toURL().openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(45000);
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
                throw new AIServiceException("AI service returned HTTP error " + code);
            }
            return extractContent(sb.toString());
        } catch (IllegalArgumentException e) {
            throw new AIServiceException("Invalid AI API URL configured.");
        } catch (IOException e) {
            throw new AIServiceException("Cannot reach the AI service (" + e.getMessage() + ")");
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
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
        if (s == null) return "";
        return s.replace("|", " ").replace("\r", " ").replace("\n", " ");
    }

    /** Makes text safe to place inside a JSON string. */
    private String escape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "").replace("\t", " ");
    }

    /** Finds the first "content":"..." in the reply and returns the decoded text inside. */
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
                else if (n == 'r') out.append('\r');
                else if (n == 't') out.append('\t');
                else if (n == 'u' && i + 4 < json.length()) {
                    String hex = json.substring(i + 1, i + 5);
                    try {
                        out.append((char) Integer.parseInt(hex, 16));
                        i += 4;
                    } catch (NumberFormatException ex) {
                        out.append("\\u").append(hex);
                        i += 4;
                    }
                } else out.append(n);
            } else if (c == '"') {
                return out.toString();
            } else {
                out.append(c);
            }
        }
        throw new AIServiceException("unexpected reply from AI");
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
