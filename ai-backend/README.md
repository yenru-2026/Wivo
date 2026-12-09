# Wivo Centralised AI Backend

A standalone HTTP service that serves the Wivo Smart Pill Box Simulator's
three AI features from ONE central place, so Wivo installations need no
individual AI API keys.

```
POST /api/v1/reports/tip      weekly adherence tip        (text model)
POST /api/v1/reports/summary  weekly caregiver summary     (text model)
POST /api/v1/tcm/analyze      TCM health image observation (vision model)
POST /api/v1/ai/text          generic text passthrough     (client-owned prompts)
POST /api/v1/ai/image         generic vision passthrough   (client-owned prompts)
GET  /health                  liveness check (authenticated)
```

The two `/api/v1/ai/*` endpoints are the **Stage 2 integration endpoints**:
the Wivo client (`AIHelper`) sends its own `userPrompt` (+ optional
`systemPrompt`; images as `imageBase64` + `mimeType`) and the backend
forwards it **verbatim** to the provider with server-side model selection.
This lets Wivo's six AI call paths (weekly tip, summary, habit tips, health
image observation, TCM image analysis with its 10-rule safety system
prompt, TCM consultation) work through the central backend while prompts
and safety rules stay client-owned and unchanged. Clients can NOT choose
provider models. The three typed endpoints remain available.

## Models (server-side, the point of centralisation)

| Feature | Model |
|---|---|
| Weekly tips + summaries | `openai/gpt-oss-120b` |
| TCM image observations | `qwen/qwen3.8-27b` |

## Security model

- The Groq API key is read **only** from the `GROQ_API_KEY` environment
  variable. Never from source, never committed, never logged.
- **Client authentication:** every endpoint (including `/health`) requires
  an `X-API-Key` header matching one of the installation tokens in the
  `WIVO_CLIENT_KEYS` environment variable. Tokens are compared in constant
  time (`MessageDigest.isEqual`) and are never logged or echoed in errors.
- **Rate limiting:** a global, thread-safe limit of **30 requests per
  minute** (sliding window). Excess requests get `429` with
  `{"code":"rate_limited","retryAfterSeconds":60}`. **NOTE: this is a
  global demo limit, not per-user production-grade quota management** —
  it protects the shared Groq key from runaway/abusive usage during a
  hackathon demo; production would need per-client quotas.
- No patient names/ids/notes and no image bytes are logged. The access log
  records endpoint + status + duration only.
- Images live in memory for one request and are **never written to disk**.
- Request limit: 12 MB (base64 images). Timeouts: 8 s connect / 30 s read.
- All errors return predictable JSON: `{"status":"error","code":"...","message":"..."}`.

## Environment variables

Two variables, set on the SERVER only (clients never see them):

| Variable | Purpose | Example |
|---|---|---|
| `GROQ_API_KEY` | Provider credential | `gsk_...` |
| `WIVO_CLIENT_KEYS` | Comma-separated installation tokens | `token1,token2` |

### Windows (PowerShell)

```powershell
$env:GROQ_API_KEY="gsk_your_groq_key"
$env:WIVO_CLIENT_KEYS="wivo-demo-2026,laptop-install-2"
mvn clean package
java -jar target/wivo-ai-backend-1.0.0.jar
```

(For a permanent setup: System Properties → Environment Variables, or
`setx GROQ_API_KEY "..."` in a NEW terminal.)

### Linux / macOS

```bash
export GROQ_API_KEY="gsk_your_groq_key"
export WIVO_CLIENT_KEYS="wivo-demo-2026,laptop-install-2"
mvn clean package
java -jar target/wivo-ai-backend-1.0.0.jar
```

(Permanent: put the exports in `~/.bashrc`, or better, in a systemd
`EnvironmentFile` with 600 permissions — see Deployment.)

### Configuring multiple installation tokens

`WIVO_CLIENT_KEYS` is a comma-separated list; **each value is one
installation's token** (e.g. one per demo laptop, one per team member):

```bash
export WIVO_CLIENT_KEYS="team-laptop-1,team-laptop-2,judge-demo"
```

Every token grants the same access. When `WIVO_CLIENT_KEYS` is unset or
empty, authentication is **disabled** and the server prints a warning at
startup — this is for local development only; never expose such a server
beyond localhost.

### Rotating / revoking tokens

- **Revoke one installation:** remove its token from `WIVO_CLIENT_KEYS`
  and restart the server. That client's requests immediately get `401`.
- **Rotate (suspected leak):** replace the token value in the env var,
  restart, then update the one client that legitimately uses it.
- **Nuclear reset:** change the entire `WIVO_CLIENT_KEYS` value; every old
  token is instantly invalid.

Rotation is just an env-var edit + restart — no database, no code.

### Demo-grade security disclaimer (read before deploying)

Tokens embedded in a **desktop application** (e.g. a `config.txt` next to
the Wivo jar) **can be extracted** by anyone with file access to that
machine — this is true of every pre-shared client secret. These tokens are
**demo-grade**: suitable for a controlled hackathon demo where you own the
client machines. The protection they provide is *revocability and rate
bounding of your shared Groq key*, not unbreakable client identity.
Production-grade options (expiring session tokens, OAuth, mTLS) are out of
scope for this project and documented as future work.

## Setup

Requirements: JDK 17+, Maven.

```bash
# 1. Set BOTH environment variables (see above).
# 2. Build:
mvn clean package
# 3. Run (default port 8080; custom port as argument):
java -jar target/wivo-ai-backend-1.0.0.jar 9090
```

Startup prints `apiKeyConfigured` and the token count — never any values.

## Tests

Unit/behaviour tests (no network, no keys, 25 tests):

```bash
mvn test
```

Covers: all validation paths, missing credentials (503), malformed bodies
(400), unknown endpoints (404), wrong methods (405), `/health`, prompt
fidelity (all five TCM safety rules verbatim), **authentication (missing /
invalid / valid tokens on all endpoints including /health; auth-disabled
mode)**, and **rate limiting (limit triggers, 429 shape, auth checked
before rate limiting, and 40 concurrent requests cannot bypass the
sliding window)**.

### Live provider tests (manual, requires the key)

```powershell
$env:GROQ_API_KEY="gsk_..."
$env:WIVO_CLIENT_KEYS="demo"
mvn clean package
java -jar target/wivo-ai-backend-1.0.0.jar 8080
```

```bash
# Weekly tip (with auth header):
curl -X POST http://localhost:8080/api/v1/reports/tip \
     -H "Content-Type: application/json" \
     -H "X-API-Key: demo" \
     -d "{\"taken\":5,\"missed\":1,\"skipped\":0}"

# Weekly summary:
curl -X POST http://localhost:8080/api/v1/reports/summary \
     -H "Content-Type: application/json" \
     -H "X-API-Key: demo" \
     -d "{\"patientName\":\"Ali\",\"taken\":5,\"missed\":1,\"skipped\":0}"

# TCM image analysis (base64 of a JPEG):
curl -X POST http://localhost:8080/api/v1/tcm/analyze \
     -H "Content-Type: application/json" \
     -H "X-API-Key: demo" \
     -d @tcm-request.json
# tcm-request.json: {"category":"TONGUE","notes":"worse in the morning","imageBase64":"<base64>"}

# Health (authenticated):
curl -H "X-API-Key: demo" http://localhost:8080/health

# Rate limit demonstration: run the health call ~31 times in a minute and
# observe the 429 {"code":"rate_limited","retryAfterSeconds":60} response.
```

## API examples

### POST /api/v1/reports/tip
Request:
```json
{"taken": 5, "missed": 1, "skipped": 0}
```
Headers: `Content-Type: application/json`, `X-API-Key: <token>`

Response 200:
```json
{"status": "ok", "text": "Try setting a daily phone reminder at the same time as your dose..."}
```
Response 401 (missing/invalid token):
```json
{"status": "error", "code": "unauthorized", "message": "Missing or invalid X-API-Key header."}
```
Response 429 (over the global 30/min limit):
```json
{"status": "error", "code": "rate_limited", "message": "Too many requests. Global limit is 30 per minute; try again shortly.", "retryAfterSeconds": 60}
```
Response 400 (missing field):
```json
{"status": "error", "code": "bad_request", "message": "Missing required field: missed"}
```
Response 503 (no server key):
```json
{"status": "error", "code": "service_unavailable",
 "message": "AI service is not configured (missing GROQ_API_KEY on the server)."}
```

### POST /api/v1/reports/summary
Request:
```json
{"patientName": "Ali", "taken": 5, "missed": 1, "skipped": 0}
```
Response 200: `{"status":"ok","text":"..."}` (2-sentence caregiver summary)

### POST /api/v1/tcm/analyze
Request:
```json
{"category": "TONGUE", "notes": "worse in the morning",
 "imageBase64": "/9j/4AAQSkZJRgABAQ..."}
```
Response 200:
```json
{"status": "ok", "text": "Visible observations: The tongue appears pink with a thin coating... \n\nLimitations and advice: Lighting and camera quality can affect..."}
```
Response 400 (bad category / bad base64): typed `bad_request` JSON.
Response 413: image body over 12 MB.

### GET /health (authenticated)
Response 200: `{"status":"ok","service":"wivo-ai-backend","apiKeyConfigured":true}`
Response 503 (no provider key): same shape with `"status":"degraded","apiKeyConfigured":false`.
Response 401 (no/invalid token).

## Deployment (HTTPS)

The server speaks plain HTTP by design; terminate TLS in front of it:

- **nginx**: `location / { proxy_pass http://127.0.0.1:8080; }` with your
  certbot/Let's Encrypt certificates. (Optional: add `limit_req_zone` for
  proxy-side rate limiting on top of the built-in one.)
- **Caddy**: `wivo-ai.example.com { reverse_proxy 127.0.0.1:8080 }` (automatic HTTPS).
- Or any TLS-terminating load balancer (AWS ALB, Cloudflare, etc.).

Systemd unit example (Linux):

```ini
[Unit]
Description=Wivo AI Backend
After=network.target

[Service]
EnvironmentFile=/etc/wivo-ai/env    # contains GROQ_API_KEY=... and WIVO_CLIENT_KEYS=... (chmod 600)
ExecStart=/usr/bin/java -jar /opt/wivo-ai-backend/wivo-ai-backend-1.0.0.jar 8080
Restart=always
User=wivo

[Install]
WantedBy=multi-user.target
```

## How the Wivo Java AIHelper connects (Stage 2 - IMPLEMENTED)

Wivo's `AIHelper` routes all six AI call paths through this backend when
`WIVO_AI_BACKEND_URL` + `WIVO_AI_BACKEND_KEY` are configured (env vars or
client `config.txt`). All public method signatures are unchanged:

| Wivo call | Method | Backend endpoint |
|---|---|---|
| Weekly report tip | `getWeeklyTip` -> `ask` | `POST /api/v1/ai/text` `{userPrompt}` |
| Weekly summary | `ask` | `POST /api/v1/ai/text` `{userPrompt}` |
| Patient habit tips | `ask` | `POST /api/v1/ai/text` `{userPrompt}` |
| Health image observation | `askImage` | `POST /api/v1/ai/image` `{userPrompt,imageBase64,mimeType}` |
| TCM image analysis | `askImageWithSystem` | `POST /api/v1/ai/image` `{systemPrompt,userPrompt,imageBase64,mimeType}` |
| TCM consultation | `askWithSystem` | `POST /api/v1/ai/text` `{systemPrompt,userPrompt}` |

Client configuration (normal distributed users need ONLY these two values):

```
# Wivo config.txt (or environment variables)
AI_BACKEND_URL=http://localhost:8080
AI_BACKEND_KEY=<one of the server's WIVO_CLIENT_KEYS tokens>
```

No `API_KEY`, `MODEL` or `VISION_MODEL` is needed on client machines. The
direct-Groq path (`WIVO_AI_API_KEY` etc.) remains available for developer
testing ONLY; there is **no silent fallback** - if the backend is
configured but unreachable, `AIServiceException` propagates and the
existing GUI fallbacks (demo mode, offline messages) take over.

Reply mapping (implemented in `AIHelper.postToBackend`):
`{"status":"ok","text":...}` -> method return value; 401 -> "backend
rejected the client key"; 429 -> "rate limit reached"; 503 -> "backend not
configured"; other errors -> `AIServiceException` with the backend's
message. `isConfigured()` returns true in backend mode, so the TCM
assistant's API-status banner and demo-mode logic work unchanged.
