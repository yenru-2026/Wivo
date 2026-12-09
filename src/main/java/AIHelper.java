import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * The only class that talks to the AI service. Text requests go through
 * ask()/askWithSystem(); image (vision) requests go through
 * askImage()/askImageWithSystem().
 * Owner: Member 4 (AI, logs and reports).
 *
 * TWO MODES (Stage 2):
 *  1. CENTRAL-BACKEND MODE (normal distributed users): when
 *     WIVO_AI_BACKEND_URL (+ WIVO_AI_BACKEND_KEY) are configured - via
 *     environment variables or config.txt - ALL requests are routed to the
 *     standalone Wivo AI backend, which holds the provider key and models.
 *     No GROQ key, MODEL or VISION_MODEL is needed on the client.
 *  2. DIRECT-GROQ MODE (developer testing only): when no backend URL is
 *     configured, the legacy direct-to-provider path is used with
 *     WIVO_AI_API_KEY etc. There is NO silent fallback between modes:
 *     if a backend is configured but unreachable, the caller gets an
 *     AIServiceException and the existing GUI fallbacks take over - the
 *     client never falls back to a direct provider call on its own.
 *
 * config.txt entries (all optional in backend mode):
 *   AI_BACKEND_URL, AI_BACKEND_KEY            (central-backend mode)
 *   API_KEY, API_URL, MODEL, VISION_MODEL     (direct-Groq dev mode only)
 * Environment variables (checked first): WIVO_AI_BACKEND_URL,
 * WIVO_AI_BACKEND_KEY, WIVO_AI_API_KEY, WIVO_AI_API_URL, WIVO_AI_MODEL,
 * WIVO_AI_VISION_MODEL. Never commit a real config.txt.
 */
public class AIHelper {

    // ---- configuration state (reloaded per request; cheap file read) ----
    private String apiKey = "";
    private String apiUrl = "";
    private String model = "";
    private String visionModel = "";
    private String backendUrl = "";
    private String backendKey = "";

    /**
     * Loads AI configuration: environment variables first (keeps secrets out
     * of source), then config.txt for values not set in the environment.
     * Backend settings take priority: if a backend URL is present, the
     * provider settings are irrelevant for normal requests.
     * Throws AIServiceException if NEITHER a backend URL+key NOR a direct
     * provider key+URL are available.
     */
    private void loadConfig() throws AIServiceException {
        backendUrl = readEnv("WIVO_AI_BACKEND_URL");
        backendKey = readEnv("WIVO_AI_BACKEND_KEY");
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
                    if (key.equals("AI_BACKEND_URL") && backendUrl.isEmpty()) backendUrl = value;
                    else if (key.equals("AI_BACKEND_KEY") && backendKey.isEmpty()) backendKey = value;
                    else if (key.equals("API_KEY") && apiKey.isEmpty()) apiKey = value;
                    else if (key.equals("API_URL") && apiUrl.isEmpty()) apiUrl = value;
                    else if (key.equals("MODEL") && model.isEmpty()) model = value;
                    else if (key.equals("VISION_MODEL") && visionModel.isEmpty()) visionModel = value;
                }
            } catch (IOException e) {
                // Config file unreadable: continue with whatever env vars provided.
            }
        }
        // Strip a trailing slash so endpoint joining is predictable.
        if (backendUrl.endsWith("/")) {
            backendUrl = backendUrl.substring(0, backendUrl.length() - 1);
        }

        if (!backendUrl.isEmpty()) {
            // Central-backend mode requires the client key.
            if (backendKey.isEmpty()) {
                throw new AIServiceException(
                        "Central AI backend URL is configured but the client key is missing. "
                        + "Set WIVO_AI_BACKEND_KEY (env or config.txt).");
            }
            return;   // backend mode: no provider credentials needed on this machine.
        }

        // Direct-Groq (developer) mode.
        if (apiKey.isEmpty() || apiKey.equals("your_key_here") || apiUrl.isEmpty()) {
            throw new AIServiceException(
                    "AI is not configured. Set WIVO_AI_BACKEND_URL + WIVO_AI_BACKEND_KEY "
                    + "(central backend, recommended) or WIVO_AI_API_KEY / WIVO_AI_API_URL "
                    + "(direct provider, developer testing).");
        }
        if (model.isEmpty()) {
            model = "openai/gpt-oss-120b";
        }
        if (visionModel.isEmpty()) {
            visionModel = "qwen/qwen3.8-27b";
        }
    }

    private static String readEnv(String name) {
        String val = System.getenv(name);
        return val == null ? "" : val.trim();
    }

    /** Returns true if EITHER backend or direct-provider credentials are available. */
    public boolean isConfigured() {
        try {
            loadConfig();
            return true;
        } catch (AIServiceException e) {
            return false;
        }
    }

    // ==================== public API (all signatures preserved) ====================

    /** Sends the prompt to the AI and returns the reply text. */
    public String ask(String prompt) throws AIServiceException {
        loadConfig();
        if (!backendUrl.isEmpty()) {
            return backendText(prompt, null);
        }
        String body = "{\"model\":\"" + escape(model) + "\",\"messages\":[{\"role\":\"user\","
                + "\"content\":\"" + escape(prompt) + "\"}]}";
        return postAndExtract(body);
    }

    /** Sends a system + user prompt pair to the text AI model. */
    public String askWithSystem(String systemPrompt, String userPrompt) throws AIServiceException {
        loadConfig();
        if (!backendUrl.isEmpty()) {
            return backendText(userPrompt, systemPrompt);
        }
        String body = "{\"model\":\"" + escape(model) + "\",\"messages\":["
                + "{\"role\":\"system\",\"content\":\"" + escape(systemPrompt) + "\"},"
                + "{\"role\":\"user\",\"content\":\"" + escape(userPrompt) + "\"}"
                + "]}";
        return postAndExtract(body);
    }

    /**
     * Sends an image plus a text prompt to the VISION model and returns the
     * reply text. The image is sent as a Base64 data URL (never plain text).
     *
     * @param prompt      the safety/observation prompt (category + notes)
     * @param imageBase64 the image bytes, already Base64-encoded (no prefix)
     * @param mimeType    "image/jpeg" or "image/png"
     */
    public String askImage(String prompt, String imageBase64, String mimeType)
            throws AIServiceException {
        loadConfig();
        if (!backendUrl.isEmpty()) {
            return backendImage(prompt, null, imageBase64, mimeType);
        }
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
        if (!backendUrl.isEmpty()) {
            return backendImage(userPrompt, systemPrompt, imageBase64, mimeType);
        }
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

    // ==================== central-backend transport ====================

    /** POSTs a text request to the backend's generic /api/v1/ai/text. */
    private String backendText(String userPrompt, String systemPrompt)
            throws AIServiceException {
        StringBuilder json = new StringBuilder("{\"userPrompt\":\"").append(escape(userPrompt))
                .append("\"");
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            json.append(",\"systemPrompt\":\"").append(escape(systemPrompt)).append("\"");
        }
        json.append("}");
        return postToBackend(backendUrl + "/api/v1/ai/text", json.toString());
    }

    /** POSTs a vision request to the backend's generic /api/v1/ai/image. */
    private String backendImage(String userPrompt, String systemPrompt,
                                String imageBase64, String mimeType)
            throws AIServiceException {
        StringBuilder json = new StringBuilder("{\"userPrompt\":\"").append(escape(userPrompt))
                .append("\"");
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            json.append(",\"systemPrompt\":\"").append(escape(systemPrompt)).append("\"");
        }
        json.append(",\"imageBase64\":\"").append(imageBase64)
                .append("\",\"mimeType\":\"").append(mimeType).append("\"");
        json.append("}");
        return postToBackend(backendUrl + "/api/v1/ai/image", json.toString());
    }

    /**
     * Shared backend transport: POST with the X-API-Key header, read the
     * {"status":"ok","text":...} envelope, map every error shape to
     * AIServiceException so existing GUI fallbacks keep working.
     * No silent direct-Groq fallback: if the backend is unreachable, the
     * exception propagates to the caller.
     */
    private String postToBackend(String endpoint, String body) throws AIServiceException {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) URI.create(endpoint).toURL().openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("X-API-Key", backendKey);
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
                // Map the backend's typed errors onto readable messages.
                String message = extractBackendMessage(sb.toString());
                if (code == 401) {
                    throw new AIServiceException("Central AI backend rejected the client key"
                            + (message.isEmpty() ? "." : " (" + message + ")"));
                }
                if (code == 429) {
                    throw new AIServiceException("Central AI backend rate limit reached"
                            + (message.isEmpty() ? ". Try again shortly." : " (" + message + ")"));
                }
                if (code == 503) {
                    throw new AIServiceException("Central AI backend is not configured"
                            + " (provider key missing on the server).");
                }
                throw new AIServiceException("Central AI backend error " + code
                        + (message.isEmpty() ? "." : " (" + message + ")"));
            }
            // Success envelope: {"status":"ok","text":"..."}
            String reply = sb.toString();
            int textIdx = reply.indexOf("\"text\"");
            if (textIdx < 0) {
                throw new AIServiceException("unexpected reply from the AI backend");
            }
            int colon = reply.indexOf(':', textIdx);
            int start = (colon < 0) ? -1 : reply.indexOf('"', colon + 1);
            if (start < 0) {
                throw new AIServiceException("unexpected reply from the AI backend");
            }
            StringBuilder out = new StringBuilder();
            for (int i = start + 1; i < reply.length(); i++) {
                char c = reply.charAt(i);
                if (c == '\\' && i + 1 < reply.length()) {
                    char n = reply.charAt(++i);
                    if (n == 'n') out.append('\n');
                    else if (n == 'r') out.append('\r');
                    else if (n == 't') out.append('\t');
                    else if (n == 'u' && i + 4 < reply.length()) {
                        String hex = reply.substring(i + 1, i + 5);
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
            throw new AIServiceException("unexpected reply from the AI backend");
        } catch (IllegalArgumentException e) {
            throw new AIServiceException("Invalid AI backend URL configured.");
        } catch (IOException e) {
            // Backend unreachable: NO silent fallback to direct-Groq mode.
            throw new AIServiceException("Cannot reach the central AI backend ("
                    + e.getMessage() + "). Check your network or the backend URL.");
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /** Best-effort extraction of "message" from a backend error envelope. */
    private static String extractBackendMessage(String json) {
        if (json == null || json.isEmpty()) {
            return "";
        }
        int idx = json.indexOf("\"message\"");
        if (idx < 0) return "";
        int colon = json.indexOf(':', idx);
        int start = (colon < 0) ? -1 : json.indexOf('"', colon + 1);
        if (start < 0) return "";
        int end = json.indexOf('"', start + 1);
        if (end < 0) return "";
        return json.substring(start + 1, end);
    }

    // ==================== direct-Groq transport (developer mode) ====================

    /** Posts the JSON body to the configured provider endpoint and extracts
     *  the reply text. Shared by every direct-mode request. */
    private String postAndExtract(String body) throws AIServiceException {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) URI.create(apiUrl).toURL().openConnection();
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

    // ==================== logging (unchanged behaviour) ====================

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
