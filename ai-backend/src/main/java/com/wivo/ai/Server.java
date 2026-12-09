package com.wivo.ai;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Wivo Centralised AI Backend - standalone HTTP server.
 *
 * Serves the three Wivo AI features so client installations need no AI keys:
 *   POST /api/v1/reports/tip     - weekly adherence tip (text model)
 *   POST /api/v1/reports/summary - weekly caregiver summary (text model)
 *   POST /api/v1/tcm/analyze     - TCM health image observation (vision model)
 *   GET  /health                 - liveness check
 *
 * SECURITY MODEL:
 *  - The Groq API key is read ONLY from the GROQ_API_KEY environment variable
 *    (never from source, never committed, never logged).
 *  - No patient names, ids, notes or image bytes are logged. The access log
 *    records only: timestamp, endpoint name, HTTP status, duration.
 *  - Images are held in memory only for the duration of one request and are
 *    never written to disk (no image storage).
 *
 * DEPLOYMENT: HTTP by default for local testing. For production put the
 * server behind an HTTPS reverse proxy (nginx/Caddy) or a TLS-terminating
 * load balancer - see DEPLOYMENT.md.
 *
 * This service is intentionally independent of the Wivo Swing application:
 * it shares no classes with it and is not imported by it.
 */
public class Server {

    /** Maximum accepted request body (images arrive as base64, ~1.4x raw). */
    static final int MAX_BODY_BYTES = 12 * 1024 * 1024;   // 12 MB

    /** Header clients must send to authenticate. */
    static final String API_KEY_HEADER = "X-API-Key";

    /** Global demo rate limit: requests per minute, enforced thread-safely. */
    static final int RATE_LIMIT_PER_MINUTE = 30;

    /** Shared client for the upstream Groq API. */
    private final GroqClient groq = new GroqClient();

    /** Allowed client tokens from the WIVO_CLIENT_KEYS env var (demo-grade,
     *  comma-separated; plain array, no Collections). Empty = auth disabled
     *  (local development only - the server warns at startup). */
    private final String[] clientKeys;

    /** Sliding-window rate limiter state (thread-safe via CAS loops). */
    private final AtomicInteger windowCount = new AtomicInteger(0);
    private final AtomicLong windowStartMs = new AtomicLong(0);

    private final HttpServer http;

    public Server(int port) throws IOException {
        this(port, loadClientKeysFromEnv());
    }

    /** Test constructor: allows injecting client keys directly (the env var
     *  cannot be set from inside a running JVM). */
    Server(int port, String[] clientKeys) throws IOException {
        this.clientKeys = clientKeys == null ? new String[0] : clientKeys;
        http = HttpServer.create(new InetSocketAddress(port), 0);
        // Thread pool: requests are IO-bound (upstream AI call), small pool is fine.
        http.setExecutor(Executors.newFixedThreadPool(8));

        http.createContext("/health", ex -> safeHandle(ex, this::handleHealth));
        http.createContext("/api/v1/reports/tip", ex -> safeHandle(ex, this::handleTip));
        http.createContext("/api/v1/reports/summary", ex -> safeHandle(ex, this::handleSummary));
        http.createContext("/api/v1/tcm/analyze", ex -> safeHandle(ex, this::handleTcmAnalyze));
        // Generic authenticated passthrough endpoints (Stage 2): the client
        // supplies its own prompts (incl. system prompts); the provider and
        // models stay server-side. Prompts are forwarded VERBATIM.
        http.createContext("/api/v1/ai/text", ex -> safeHandle(ex, this::handleAiText));
        http.createContext("/api/v1/ai/image", ex -> safeHandle(ex, this::handleAiImage));
        // Everything else -> 404 JSON.
        http.createContext("/", ex -> safeHandle(ex, this::handleNotFound));
    }

    /** Reads WIVO_CLIENT_KEYS ("token1,token2,...") into a plain array. */
    private static String[] loadClientKeysFromEnv() {
        String raw = System.getenv("WIVO_CLIENT_KEYS");
        if (raw == null || raw.isBlank()) {
            return new String[0];
        }
        String[] parts = raw.split(",");
        int count = 0;
        for (int i = 0; i < parts.length; i++) {
            String t = parts[i].trim();
            if (!t.isEmpty()) {
                count++;
            }
        }
        String[] keys = new String[count];
        int index = 0;
        for (int i = 0; i < parts.length; i++) {
            String t = parts[i].trim();
            if (!t.isEmpty()) {
                keys[index] = t;
                index++;
            }
        }
        return keys;
    }

    /** Starts the server (blocking). */
    public void start() {
        http.start();
        System.out.println("Wivo AI backend listening on port "
                + http.getAddress().getPort()
                + " (GROQ_API_KEY " + (GroqClient.hasApiKey() ? "configured" : "MISSING") + ")");
        if (clientKeys.length == 0) {
            // No tokens configured: auth is DISABLED (local development only).
            System.out.println("WARNING: WIVO_CLIENT_KEYS is not set - client authentication"
                    + " is DISABLED. Set it before exposing this server beyond localhost.");
        } else {
            System.out.println("Client authentication enabled (" + clientKeys.length
                    + " installation token(s) configured).");
        }
    }

    /** Stops the server (used by tests). */
    public void stop() {
        http.stop(0);
    }

    // ---------- request handling ----------

    /** Wraps every handler with uniform JSON error responses and logging. */
    private interface Handler {
        void handle(HttpExchange ex) throws Exception;
    }

    private void safeHandle(HttpExchange ex, Handler handler) {
        long t0 = System.currentTimeMillis();
        int status = 500;
        try {
            // 1. AUTHENTICATION (all endpoints, including /health).
            if (!checkAuth(ex)) {
                status = 401;
                sendJson(ex, 401, Json.error("unauthorized",
                        "Missing or invalid " + API_KEY_HEADER + " header."));
            } else if (!tryAcquireRate()) {
                // 2. GLOBAL RATE LIMIT (thread-safe sliding window).
                status = 429;
                sendJson(ex, 429, Json.rateLimited());
            } else {
                handler.handle(ex);
            }
            status = ex.getResponseCode() < 0 ? status : ex.getResponseCode();
        } catch (ApiException e) {
            // Predictable, typed errors from our own validation/provider layer.
            status = e.httpStatus;
            sendJson(ex, e.httpStatus, e.toJson());
        } catch (Exception e) {
            // Unexpected failure - no internals leaked to the client.
            status = 500;
            sendJson(ex, 500, Json.error("internal_error", "Unexpected server error."));
        } finally {
            // Access log WITHOUT patient data, keys or tokens: endpoint,
            // status, duration. Requests rejected by auth/rate limits are
            // logged the same way (no token values ever appear).
            System.out.println("[access] " + ex.getRequestMethod() + " "
                    + ex.getRequestURI().getPath() + " -> " + status
                    + " (" + (System.currentTimeMillis() - t0) + " ms)");
            ex.close();
        }
    }

    /**
     * Constant-time token validation. Returns true when the request's
     * X-API-Key matches one of the configured installation tokens.
     * When NO tokens are configured (local development), all requests are
     * allowed and the startup output warns about it.
     * Tokens are never logged and never echoed in error messages.
     */
    private boolean checkAuth(HttpExchange ex) {
        if (clientKeys.length == 0) {
            return true;   // auth disabled (local development only)
        }
        String provided = ex.getRequestHeaders().getFirst(API_KEY_HEADER);
        if (provided == null || provided.isBlank()) {
            return false;
        }
        byte[] providedBytes = provided.getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < clientKeys.length; i++) {
            byte[] expected = clientKeys[i].getBytes(StandardCharsets.UTF_8);
            // Constant-time comparison prevents timing attacks that would
            // otherwise reveal a valid token byte by byte.
            if (MessageDigest.isEqual(providedBytes, expected)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Global sliding-window rate limiter: at most RATE_LIMIT_PER_MINUTE
     * requests per 60-second window across ALL clients. Thread-safe via
     * atomic CAS loops, so concurrent requests cannot bypass the limit.
     * NOTE: this is a DEMO-grade global limit, not per-user production
     * quota management (see README).
     */
    private boolean tryAcquireRate() {
        long now = System.currentTimeMillis();
        long windowStart = windowStartMs.get();
        if (now - windowStart >= 60_000L) {
            // New window: try to reset it (only one thread wins the CAS).
            if (windowStartMs.compareAndSet(windowStart, now)) {
                windowCount.set(1);
                return true;
            }
            // Another thread reset the window concurrently: fall through
            // and count against the fresh window below.
        }
        for (;;) {
            int count = windowCount.get();
            if (count >= RATE_LIMIT_PER_MINUTE) {
                return false;
            }
            if (windowCount.compareAndSet(count, count + 1)) {
                return true;
            }
            // CAS failed (concurrent request): retry with the new value.
        }
    }

    private void handleHealth(HttpExchange ex) throws IOException {
        if (!"GET".equals(ex.getRequestMethod())) {
            methodNotAllowed(ex);
            return;
        }
        boolean ready = GroqClient.hasApiKey();
        String body = "{\"status\":\"" + (ready ? "ok" : "degraded")
                + "\",\"service\":\"wivo-ai-backend\",\"apiKeyConfigured\":" + ready + "}";
        sendJson(ex, ready ? 200 : 503, body);
    }

    private void handleTip(HttpExchange ex) throws Exception {
        requirePost(ex);
        org.json.JSONObject req = readJsonBody(ex);
        int taken = requireInt(req, "taken", 0, 100000);
        int missed = requireInt(req, "missed", 0, 100000);
        int skipped = requireInt(req, "skipped", 0, 100000);
        String text = groq.ask(Prompts.weeklyTip(taken, missed, skipped));
        sendOk(ex, text);
    }

    private void handleSummary(HttpExchange ex) throws Exception {
        requirePost(ex);
        org.json.JSONObject req = readJsonBody(ex);
        String patientName = requireString(req, "patientName", 1, 100);
        int taken = requireInt(req, "taken", 0, 100000);
        int missed = requireInt(req, "missed", 0, 100000);
        int skipped = requireInt(req, "skipped", 0, 100000);
        String text = groq.ask(Prompts.weeklySummary(patientName, taken, missed, skipped));
        sendOk(ex, text);
    }

    private void handleTcmAnalyze(HttpExchange ex) throws Exception {
        requirePost(ex);
        org.json.JSONObject req = readJsonBody(ex);
        String category = requireCategory(req);
        String notes = optionalString(req, "notes", 0, 500);
        String imageBase64 = requireBase64Image(req);
        String mimeType = imageBase64.startsWith("iVBOR") ? "image/png" : "image/jpeg";
        String text = groq.askImage(Prompts.tcmObservation(category, notes), imageBase64, mimeType);
        sendOk(ex, text);
    }

    private void handleNotFound(HttpExchange ex) throws IOException {
        sendJson(ex, 404, Json.error("not_found",
                "Unknown endpoint. Use /api/v1/reports/tip, /api/v1/reports/summary,"
                + " /api/v1/tcm/analyze, /api/v1/ai/text, /api/v1/ai/image or /health."));
    }

    // ---------- Stage 2: generic authenticated passthrough endpoints ----------

    /**
     * POST /api/v1/ai/text - generic text passthrough.
     * Body: {"userPrompt": "...", "systemPrompt": "..." (optional)}.
     * The prompt is forwarded VERBATIM (the client owns prompt content,
     * including safety rules); the provider and model stay server-side.
     */
    private void handleAiText(HttpExchange ex) throws Exception {
        requirePost(ex);
        org.json.JSONObject req = readJsonBody(ex);
        String userPrompt = requireString(req, "userPrompt", 1, 32000);
        String systemPrompt = optionalString(req, "systemPrompt", 0, 32000);
        String text = (systemPrompt == null || systemPrompt.isEmpty())
                ? groq.ask(userPrompt)
                : groq.askWithSystem(systemPrompt, userPrompt);
        sendOk(ex, text);
    }

    /**
     * POST /api/v1/ai/image - generic vision passthrough.
     * Body: {"userPrompt": "...", "systemPrompt": "..." (optional),
     *        "imageBase64": "...", "mimeType": "image/jpeg"|"image/png"}.
     * Prompt content (incl. TCM safety rules and [SECTION] output
     * requirements) is forwarded verbatim; the vision model stays
     * server-side and clients cannot choose models.
     */
    private void handleAiImage(HttpExchange ex) throws Exception {
        requirePost(ex);
        org.json.JSONObject req = readJsonBody(ex);
        String userPrompt = requireString(req, "userPrompt", 1, 32000);
        String systemPrompt = optionalString(req, "systemPrompt", 0, 32000);
        String imageBase64 = requireBase64Image(req);
        String mimeType = requireMimeType(req);
        String text = (systemPrompt == null || systemPrompt.isEmpty())
                ? groq.askImage(userPrompt, imageBase64, mimeType)
                : groq.askImageWithSystem(systemPrompt, userPrompt, imageBase64, mimeType);
        sendOk(ex, text);
    }

    /** Accepts only image/jpeg and image/png. */
    private String requireMimeType(org.json.JSONObject req) throws IOException {
        if (!req.has("mimeType")) {
            throw badField("Missing required field: mimeType");
        }
        String mime = req.optString("mimeType", "").trim().toLowerCase();
        if (!"image/jpeg".equals(mime) && !"image/png".equals(mime)) {
            throw badField("Field 'mimeType' must be image/jpeg or image/png.");
        }
        return mime;
    }

    // ---------- validation helpers ----------

    private void requirePost(HttpExchange ex) throws IOException {
        if (!"POST".equals(ex.getRequestMethod())) {
            sendJson(ex, 405, Json.error("method_not_allowed", "Use POST for this endpoint."));
            throw new AlreadyRespondedException();
        }
    }

    /** Reads and parses the JSON body with a size limit. */
    private org.json.JSONObject readJsonBody(HttpExchange ex) throws IOException {
        if (ex.getRequestHeaders().getFirst("Content-Length") != null) {
            try {
                long declared = Long.parseLong(ex.getRequestHeaders().getFirst("Content-Length"));
                if (declared > MAX_BODY_BYTES) {
                    sendJson(ex, 413, Json.error("payload_too_large",
                            "Request body exceeds " + (MAX_BODY_BYTES / (1024 * 1024)) + " MB limit."));
                    throw new AlreadyRespondedException();
                }
            } catch (NumberFormatException ignore) {
                // fall through to the stream-based check below
            }
        }
        byte[] body;
        try (InputStream is = ex.getRequestBody()) {
            body = is.readNBytes(MAX_BODY_BYTES + 1);
        }
        if (body.length > MAX_BODY_BYTES) {
            sendJson(ex, 413, Json.error("payload_too_large",
                    "Request body exceeds " + (MAX_BODY_BYTES / (1024 * 1024)) + " MB limit."));
            throw new AlreadyRespondedException();
        }
        if (body.length == 0) {
            sendJson(ex, 400, Json.error("bad_request", "Empty request body."));
            throw new AlreadyRespondedException();
        }
        try {
            return new org.json.JSONObject(new String(body, StandardCharsets.UTF_8));
        } catch (org.json.JSONException e) {
            sendJson(ex, 400, Json.error("bad_request", "Body must be valid JSON."));
            throw new AlreadyRespondedException();
        }
    }

    private int requireInt(org.json.JSONObject req, String field, int min, int max)
            throws IOException {
        if (!req.has(field)) {
            throw badField("Missing required field: " + field);
        }
        try {
            int value = req.getInt(field);
            if (value < min || value > max) {
                throw badField("Field '" + field + "' must be between " + min + " and " + max + ".");
            }
            return value;
        } catch (org.json.JSONException e) {
            throw badField("Field '" + field + "' must be an integer.");
        }
    }

    private String requireString(org.json.JSONObject req, String field, int minLen, int maxLen)
            throws IOException {
        if (!req.has(field)) {
            throw badField("Missing required field: " + field);
        }
        String value = req.optString(field, "");
        if (value.length() < minLen || value.length() > maxLen) {
            throw badField("Field '" + field + "' must be " + minLen + "-" + maxLen
                    + " characters.");
        }
        return value;
    }

    private String optionalString(org.json.JSONObject req, String field, int minLen, int maxLen)
            throws IOException {
        if (!req.has(field) || req.isNull(field)) {
            return "";
        }
        String value = req.optString(field, "");
        if (value.length() < minLen || value.length() > maxLen) {
            throw badField("Optional field '" + field + "' must be at most " + maxLen
                    + " characters.");
        }
        return value;
    }

    /** Only the five known categories are accepted. */
    private String requireCategory(org.json.JSONObject req) throws IOException {
        String category = requireString(req, "category", 1, 20).toUpperCase();
        if (!"FACE".equals(category) && !"TONGUE".equals(category)
                && !"HANDS".equals(category) && !"FINGERNAILS".equals(category)
                && !"OTHER".equals(category)) {
            throw badField("Field 'category' must be FACE, TONGUE, HANDS, FINGERNAILS or OTHER.");
        }
        return category;
    }

    /** Validates the base64 image: present, sane length, plausible base64. */
    private String requireBase64Image(org.json.JSONObject req) throws IOException {
        if (!req.has("imageBase64")) {
            throw badField("Missing required field: imageBase64");
        }
        String image = req.optString("imageBase64", "");
        if (image.length() < 100) {
            throw badField("Field 'imageBase64' is too short to be an image.");
        }
        // Base64 sanity check (characters only; full decode happens upstream).
        for (int i = 0; i < image.length(); i++) {
            char c = image.charAt(i);
            boolean ok = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9') || c == '+' || c == '/' || c == '=';
            if (!ok) {
                throw badField("Field 'imageBase64' is not valid base64.");
            }
        }
        return image;
    }

    private Server.ApiException badField(String message) {
        return new Server.ApiException(400, "bad_request", message);
    }

    // ---------- response helpers ----------

    private void methodNotAllowed(HttpExchange ex) throws IOException {
        sendJson(ex, 405, Json.error("method_not_allowed", "Use GET for this endpoint."));
    }

    private void sendOk(HttpExchange ex, String text) throws IOException {
        sendJson(ex, 200, Json.ok(text));
    }

    static void sendJson(HttpExchange ex, int status, String body) {
        try {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            ex.sendResponseHeaders(status, bytes.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(bytes);
            }
        } catch (IOException ignored) {
            // Client went away; nothing to do.
        }
    }

    /** Internal control flow: response already sent (4xx via handler). */
    static class AlreadyRespondedException extends RuntimeException {
        AlreadyRespondedException() {
            super(null, null, false, false);   // no stack trace, no message
        }
    }

    /** Typed API error with a predictable JSON shape. */
    static class ApiException extends RuntimeException {
        final int httpStatus;
        private final String code;
        private final String message;

        ApiException(int httpStatus, String code, String message) {
            super(message, null, false, false);
            this.httpStatus = httpStatus;
            this.code = code;
            this.message = message;
        }

        String toJson() {
            return Json.error(code, message);
        }
    }

    // ---------- entry point ----------

    public static void main(String[] args) throws IOException {
        int port = 8080;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("Usage: java com.wivo.ai.Server [port]   (default 8080)");
                System.exit(1);
            }
        }
        new Server(port).start();
    }
}
