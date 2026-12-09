package com.wivo.ai;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Upstream client for the Groq chat-completions API - the server-side
 * equivalent of Wivo's AIHelper.
 *
 * SECURITY: the API key comes ONLY from the GROQ_API_KEY environment
 * variable. It is never logged, never returned in errors, and never read
 * from any file in the repository.
 *
 * Models are fixed server-side (this is the point of centralisation):
 *   text  : openai/gpt-oss-120b   (weekly tips + summaries)
 *   vision: qwen/qwen3.8-27b      (TCM image observations)
 */
class GroqClient {

    private static final String GROQ_URL =
            "https://api.groq.com/openai/v1/chat/completions";
    private static final String TEXT_MODEL = "openai/gpt-oss-120b";
    private static final String VISION_MODEL = "qwen/qwen3.8-27b";

    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 30000;

    static boolean hasApiKey() {
        String key = System.getenv("GROQ_API_KEY");
        return key != null && !key.isBlank();
    }

    private static String apiKey() {
        String key = System.getenv("GROQ_API_KEY");
        if (key == null || key.isBlank()) {
            throw new Server.ApiException(503, "service_unavailable",
                    "AI service is not configured (missing GROQ_API_KEY on the server).");
        }
        return key;
    }

    /** Text request (string content), like AIHelper.ask(). */
    String ask(String prompt) {
        JSONObject body = new JSONObject()
                .put("model", TEXT_MODEL)
                .put("messages", new JSONArray()
                        .put(new JSONObject().put("role", "user").put("content", prompt)));
        return postAndExtract(body.toString());
    }

    /** System + user text request, like AIHelper.askWithSystem(). */
    String askWithSystem(String systemPrompt, String userPrompt) {
        JSONObject body = new JSONObject()
                .put("model", TEXT_MODEL)
                .put("messages", new JSONArray()
                        .put(new JSONObject().put("role", "system").put("content", systemPrompt))
                        .put(new JSONObject().put("role", "user").put("content", userPrompt)));
        return postAndExtract(body.toString());
    }

    /** Vision request (text part + base64 data-URL image part), like AIHelper.askImage(). */
    String askImage(String prompt, String imageBase64, String mimeType) {
        JSONObject body = new JSONObject()
                .put("model", VISION_MODEL)
                .put("messages", new JSONArray()
                        .put(new JSONObject().put("role", "user")
                                .put("content", new JSONArray()
                                        .put(new JSONObject().put("type", "text")
                                                .put("text", prompt))
                                        .put(new JSONObject().put("type", "image_url")
                                                .put("image_url", new JSONObject()
                                                        .put("url", "data:" + mimeType
                                                                + ";base64," + imageBase64))))));
        return postAndExtract(body.toString());
    }

    /** Vision request with a system instruction, like AIHelper.askImageWithSystem(). */
    String askImageWithSystem(String systemPrompt, String userPrompt,
                              String imageBase64, String mimeType) {
        JSONObject body = new JSONObject()
                .put("model", VISION_MODEL)
                .put("messages", new JSONArray()
                        .put(new JSONObject().put("role", "system").put("content", systemPrompt))
                        .put(new JSONObject().put("role", "user")
                                .put("content", new JSONArray()
                                        .put(new JSONObject().put("type", "text")
                                                .put("text", userPrompt))
                                        .put(new JSONObject().put("type", "image_url")
                                                .put("image_url", new JSONObject()
                                                        .put("url", "data:" + mimeType
                                                                + ";base64," + imageBase64))))));
        return postAndExtract(body.toString());
    }

    // ---------- transport (shared by all request shapes) ----------

    private String postAndExtract(String body) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(GROQ_URL).openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + apiKey());
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setDoOutput(true);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            InputStream in = (code >= 200 && code < 300)
                    ? conn.getInputStream() : conn.getErrorStream();
            String reply = "";
            if (in != null) {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        sb.append(line);
                    }
                }
                reply = sb.toString();
            }
            if (code == 401 || code == 403) {
                // Never include the key or the upstream body in the message.
                throw new Server.ApiException(502, "provider_auth_error",
                        "The AI provider rejected the server's credentials.");
            }
            if (code == 429) {
                throw new Server.ApiException(429, "provider_rate_limited",
                        "The AI provider is rate limiting requests. Try again shortly.");
            }
            if (code < 200 || code >= 300) {
                throw new Server.ApiException(502, "provider_error",
                        "The AI provider returned error " + code + ".");
            }
            return extractText(reply);
        } catch (IOException e) {
            throw new Server.ApiException(504, "provider_unreachable",
                    "Cannot reach the AI provider (timeout or network failure).");
        }
    }

    /** Extracts choices[0].message.content using the org.json parser. */
    private String extractText(String reply) {
        try {
            JSONObject json = new JSONObject(reply);
            JSONArray choices = json.getJSONArray("choices");
            if (choices.length() == 0) {
                throw new Server.ApiException(502, "provider_error",
                        "The AI provider returned no content.");
            }
            String content = choices.getJSONObject(0)
                    .getJSONObject("message").getString("content");
            if (content == null || content.isBlank()) {
                throw new Server.ApiException(502, "provider_error",
                        "The AI provider returned empty content.");
            }
            return content;
        } catch (org.json.JSONException e) {
            throw new Server.ApiException(502, "provider_error",
                    "Unexpected reply format from the AI provider.");
        }
    }
}
