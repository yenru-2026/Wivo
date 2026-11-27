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
 * The only class that talks to the AI service. Every AI request goes through ask().
 * Owner: Member 4 (AI, logs and reports).
 *
 * Reads API_KEY, API_URL and MODEL from config.txt (never commit the real file).
 * The request and reply layout below follows the common "chat completions" style.
 * Compare it with the ILMUCode guide and adjust the body and extractContent() if different.
 */
public class AIHelper {

    private String apiKey = "";
    private String apiUrl = "";
    private String model = "";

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
            }
        } catch (IOException e) {
            throw new AIServiceException("config.txt not found");
        }
        if (apiKey.isEmpty() || apiKey.equals("your_key_here") || apiUrl.isEmpty()) {
            throw new AIServiceException("API key or URL not set in config.txt");
        }
    }

    /** Sends the prompt to the AI and returns the reply text. */
    public String ask(String prompt) throws AIServiceException {
        loadConfig();
        try {
            String body = "{\"model\":\"" + model + "\",\"messages\":[{\"role\":\"user\","
                    + "\"content\":\"" + escape(prompt) + "\"}]}";

            HttpURLConnection conn = (HttpURLConnection) new URL(apiUrl).openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(20000);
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
