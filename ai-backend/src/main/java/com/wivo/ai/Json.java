package com.wivo.ai;

import org.json.JSONObject;

/** Predictable JSON response builders. */
final class Json {

    private Json() { }

    /** Success: {"status":"ok","text":"..."}. */
    static String ok(String text) {
        return new JSONObject().put("status", "ok").put("text", text).toString();
    }

    /** Error: {"status":"error","code":"...","message":"..."}. */
    static String error(String code, String message) {
        return new JSONObject().put("status", "error").put("code", code)
                .put("message", message).toString();
    }

    /** Rate limit: {"status":"error","code":"rate_limited","message":...,
     *  "retryAfterSeconds":60}. The window is 60 s by design. */
    static String rateLimited() {
        return new JSONObject().put("status", "error").put("code", "rate_limited")
                .put("message", "Too many requests. Global limit is 30 per minute;"
                        + " try again shortly.")
                .put("retryAfterSeconds", 60).toString();
    }
}
