# Smart Pill Box Simulator (Group WIVO)

**WIX1002 Fundamentals of Programming Group Project / FOP Hackathon 2026**

**Track:** Healthcare — SDG 3 (Good Health and Well-being) & SDG 10 (Reduced Inequalities)

A Java application (52 classes: 32 backend/model/service/console/exception + 20 Java Swing GUI) that simulates a 7-day smart pill box with a redesigned 15-screen Java Swing desktop interface (`GuiMain`) and a secondary console interface (`Main` → `ConsoleApp`).

A caregiver registers patients, sets up scheduled medicines, monitors stock and alerts, generates weekly adherence reports, uploads patient health photos for non-diagnostic AI visual observation, and reviews linked patients' saved TCM wellness histories in read-only mode.

Patients confirm, skip, or mark missed doses within a 30-minute confirmation window on the "Today's Rhythm" dashboard, view live dose statuses and dose history, trigger emergency alerts, receive inline AI adherence habit tips, review their saved health observation history, and use the AI Traditional Chinese Medicine (TCM) Wellness Assistant for non-diagnostic visual and consultation-based wellness guidance.

> **Disclaimer:** Alarms, caregiver notifications, emergency presses, AI visual observations, and AI TCM wellness assessments are simulated, non-diagnostic educational tools. No real SMS/WhatsApp messages are sent, and AI outputs do not constitute medical diagnosis, clinical treatment, or medication dosage advice.

---

## Key Features

### 1. 7-Day Smart Compartments & Simulated Clock

Models `MON`–`SUN` compartments with per-patient alarm modes (`LOUD`, `VIBRATE`, `BOTH`) and an adjustable simulated weekday/time clock (`data/settings.txt`) so scheduled events and missed doses can be tested without waiting in real time.

### 2. 30-Minute Confirmation Window & Single-Log Rule

Enforces `[scheduled time, +30 min)` dose confirmation/skipping, blocks duplicate confirmations, supports per-dose (`Mark Taken` / `Skip` / `Miss`) and batch (`Confirm Due` / `Skip Due`) actions, deducts pill stock on `TAKEN`, blocks confirmation at `0` pills (`OutOfStockException`), and flags low stock (`< 5` pills).

### 3. Redesigned Soft Sage / Macaron GUI

(`GuiTheme`, `GuiDialog`, `GuiTableKit`)

Features a cohesive 15-screen `CardLayout` desktop interface with a plain-array navigation stack (`navStack[64]`), custom styled modal dialogs (`GuiDialog`), a "Today's Rhythm" Patient Dashboard with visual stock bars and inline AI Habit Companion, and a Caregiver Bento Dashboard with a top-level `Select Patient:` filter and live summary metric cards.

### 4. Caregiver Monitoring & Weekly Reports

Alerts linked caregivers on missed doses, low stock, and patient emergency button presses (`logs/caregiver_alerts.txt`); exports weekly adherence summaries to `reports/report_<patientId>.txt`.

### 5. AI Adherence Coach (`AIHelper.ask`)

Connects to the Groq Chat Completions API (`HttpURLConnection`, 10 s connect / 45 s read timeouts) to generate inline patient habit tips, weekly adherence tips, and caregiver AI weekly summaries, with offline `AIServiceException` fallbacks.

### 6. AI Visual Health Observation (`AIHelper.askImage`)

Allows caregivers to upload `JPG`, `JPEG`, or `PNG` photos (`FACE`, `TONGUE`, `HANDS`, `FINGERNAILS`, `OTHER`; max 10 MB, min 50×50 px), saves re-encoded images under `data/health_images/`, generates structured non-diagnostic visual observations via `VISION_MODEL`, and provides read-only observation history for patients alongside a fixed medical disclaimer.

### 7. AI TCM Wellness Assistant

(`TCMAnalysisService`, `GuiTCMAssistantPanel`, `GuiTCMResultPanel`, `GuiTCMHistoryPanel`)

Offers patient-facing non-diagnostic wellness tools across two categories:

**Category A — AI Visual Health Assessment (`TCMImageAnalysisService`):**
- Tongue Analysis
- Facial Complexion Analysis
- Wound Assessment (with image validation, brightness/contrast quality feedback, and wound-progress comparison in history)

**Category B — AI Health Consultation (`TCMHealthConsultationService`):**

9 optional structured wellness questions (symptoms, energy, sleep, digestion, thermal sensation, appetite, headaches/dizziness, exercise, and stress) plus free-text notes.

Enforces a wellness disclaimer gate, urgent red-flag keyword checks, structured dietary/lifestyle/wellness cards, offline Demo/Mock Mode fallbacks, private local storage via `TCMFileManager`, patient-controlled record deletion, and read-only caregiver history access.

### 8. Array-Only Backend (No Java Collections)

Built strictly with fixed-capacity plain Java arrays and integer counters (`Patient[50]`, `Caregiver[50]`, `DoseLog[1000]`, `HealthImageRecord[200]`, `TCMAssessment[300]`, `Medication[20]`, `String[10]`, `Compartment[7]`, `String[64] navStack`, `String[] QUESTIONS`, `String[][] QUESTION_OPTIONS`)—zero `java.util` Collections imported.

---

## How to Run

### Prerequisites

- JDK 17 or newer (configured in `pom.xml` with `maven.compiler.release=17`)
- Optional: Apache Maven or NetBeans (`pom.xml` and `nbactions.xml` included)

### 1. Configure API Key (Optional for Offline / Demo Mode)

Copy `config.example.txt` to `config.txt` in the project root and insert your Groq API key:

```properties
API_KEY=your_key_here
API_URL=https://api.groq.com/openai/v1/chat/completions
MODEL=openai/gpt-oss-120b
VISION_MODEL=qwen/qwen3.8-27b
```

You may also override any setting with environment variables: `WIVO_AI_API_KEY`, `WIVO_AI_API_URL`, `WIVO_AI_MODEL`, and `WIVO_AI_VISION_MODEL`.

(If `config.txt` is missing, has a placeholder key, or there is no internet connection, text AI features display predefined offline fallbacks, visual observation displays a warning while preserving uploaded photos and records, and the AI TCM Wellness Assistant supports structured Demo / Mock Mode.)

### 2. Compile & Run from Terminal (Project Root)

Run from the project root folder (the directory containing `src/` and `data/`) so relative paths (`data/`, `logs/`, `reports/`) resolve properly:

```bash
# Compile all 52 Java classes
javac -d target/classes src/main/java/*.java

# Option A: Launch the 15-screen Java Swing Desktop GUI (Recommended)
java -cp target/classes GuiMain

# Option B: Launch the Console Application
java -cp target/classes Main
```

Alternatively, with Maven:

```bash
mvn compile
mvn exec:java
```

(In `pom.xml`, `exec.mainClass` defaults to `GuiMain`. To run the console app via Maven, use `mvn exec:java -Dexec.mainClass="Main"`.)

### Demo Accounts

Created automatically on a true first run (when `data/` is empty and `data/demo.txt` does not exist):

| Role | Login ID | Password | Name |
|---|---|---|---|
| Patient | `P001` | `1234` | Ali |
| Caregiver | `C001` | `1234` | Siti |

---

## Project Architecture & Class Owners (52 Classes)

| Member | Role / Area | Classes Completed |
|---|---|---|
| Member 1 (`LAI YEN RU` — 26005002) | Core Development, Scheduling & GUI Framework (14 classes) | **Backend:** `Main`, `ConsoleApp`, `PillBoxController`, `AlarmSchedule`, `Compartment`, `TCMAssessment`<br>**GUI:** `GuiMain`, `GuiTheme`, `GuiTableKit`, `GuiDialog`, `GuiWelcomePanel`, `GuiLoginPanel`, `GuiRegisterPanel`, `GuiSimTimePanel` |
| Member 2 (`KANG ZHI XUAN` — 25006035) | User Management, Patient Dashboard & Patient TCM Screens (12 classes) | **Backend & Models:** `User` (abstract), `Patient`, `Caregiver`, `InputHelper`, `TCMAssessmentType`, `TCMAssessmentResult`, `TCMImageRecord`, `InvalidTCMImageException`<br>**GUI:** `GuiPatientPanel`, `GuiTCMAssistantPanel`, `GuiTCMResultPanel`, `GuiTCMHistoryPanel` |
| Member 3 (`CHIN KAI YUE` — 26005293) | Medication, Persistence, Exceptions & Caregiver Operations (14 classes) | **Backend:** `Medication`, `DoseLog`, `FileManager`, `TCMFileManager`, `AlertManager`<br>**Exceptions:** `PillBoxException`, `InvalidInputException`, `LoginFailedException`, `MedicationNotFoundException`, `OutOfStockException`<br>**GUI:** `GuiCaregiverPanel`, `GuiStockPanel`, `GuiAlertsPanel`, `GuiLogsPanel` |
| Member 4 (`PUA YING MIN` — 26004870) | AI Services, Visual Health Observation, Reports & Docs (12 classes) | **Backend:** `AIHelper`, `HealthImageRecord`, `AIServiceException`, `ReportGenerator`, `TCMAnalysisService` (abstract), `TCMImageAnalysisService`, `TCMHealthConsultationService`, `TCMAnalysisException`<br>**GUI:** `GuiHealthImagePanel`, `GuiHealthHistoryPanel`, `GuiReportsPanel`, `GuiResultPanel`<br>**Docs:** Project Report, `README.md`, Demo Video |

---

## Git & Collaboration Rules

- Never commit `config.txt` or real API keys (keep `config.txt` and private `data/tcm_assessments/images/` ignored in `.gitignore`, and use placeholder values in `config.example.txt`).
- Pull the latest changes before starting work, develop on feature branches, and merge via pull requests with clear commit messages.

---

## Data & Log File Formats

All text files store one record per line with fields separated by `|` (`|` characters and line breaks are stripped/rejected inside user fields). Main data files (`FileManager`) and TCM assessment records (`TCMFileManager`) are updated atomically via staged `.tmp` replacement.

| File Path | Format | Example / Notes |
|---|---|---|
| `data/users.txt` | `id\|name\|username\|password\|role\|extra` | `P001\|AKAL\|P001\|1234\|PATIENT\|VIBRATE` (`extra` is alarm mode for patients or phone for caregivers; legacy 5-field lines auto-migrate) |
| `data/caregivers.txt` | `caregiverId\|patientId\|phone` | `C001\|P001\|012-3456789` |
| `data/medicines.txt` | `medicineId\|patientId\|name\|dose\|time\|days\|stock\|remarks` | `M001\|P002\|Metformin\|500mg\|08:00\|DAILY\|19\|May cause nausea` |
| `data/dose_log.txt` | `patientId\|medicine\|date\|time\|status` | `P001\|Vitamin C\|2026-11-30\|08:00\|TAKEN` (`TAKEN`, `MISSED`, or `SKIPPED`) |
| `data/settings.txt` | `day\|time` | `TUE\|13:00` (persisted simulated clock) |
| `data/demo.txt` | (empty marker file) | Prevents re-seeding demo accounts after data reset |
| `data/health_images/records.txt` | `recordId\|patientId\|category\|imagePath\|uploadDate\|observation\|notes` | `H0001\|P001\|TONGUE\|data/health_images/tongue_h0001_20261207_175643.jpg\|2026-12-07 17:56\|...\|-` |
| `data/health_images/<file>` | Re-encoded `.jpg` or `.png` image | Stored alongside `records.txt` (max 200 records, IDs `H0001`–`H9999`) |
| `data/tcm_assessments/assessments.txt` | 15 pipe-delimited fields (`assessmentId\|patientId\|assessmentType\|dateTime\|imagePath\|patientInput\|summary\|observations\|tcmInterpretation\|dietary\|lifestyle\|wellness\|warningSigns\|disclaimer\|demoMode`) | `TCM0001\|P001\|TONGUE\|2026-12-09 10:30\|data/tcm_assessments/images/...\|...\|false` (max 300 records, IDs `TCM0001`–`TCM9999`) |
| `data/tcm_assessments/images/<file>` | Private local `.jpg` or `.png` image | Stored privately by `TCMFileManager.saveAssessmentImage()` and removed when records are deleted or reset |
| `logs/ai_log.txt` | `timestamp\|patientId\|prompt\|reply` | Generated automatically for every AI response |
| `logs/caregiver_alerts.txt` | `timestamp\|caregiverId\|message` | Generated automatically on missed doses, low stock, or emergency alerts |
| `reports/report_<patientId>.txt` | Plain-text weekly adherence summary | Generated via `ReportGenerator` (`GuiReportsPanel` or caregiver console menu) |

---

## AI Setup & Responsible Use

### Text Requests (`AIHelper.ask` & `askWithSystem`)

Used for inline patient habit tips, weekly report adherence suggestions, caregiver AI weekly summaries, and the 9-question TCM Health Consultation via `MODEL`. Prompts explicitly forbid recommending or altering medication dosages.

### Multimodal Vision Requests (`AIHelper.askImage` & `askImageWithSystem`)

Encodes saved health and TCM photos as Base64 data URLs and sends them to `VISION_MODEL` (default `qwen/qwen3.8-27b`) with a 10-second connection timeout and 45-second read timeout.

### Non-Diagnostic Guardrails & Safety

Visual health observation prompts (`buildObservationPrompt`) enforce five rules:

1. Describe only visible characteristics.
2. Never diagnose conditions.
3. Never infer age/ethnicity/identity.
4. Explain lighting/camera limitations.
5. Recommend consulting a doctor when unusual characteristics appear.

`TCMAnalysisService` enforces `BASE_SYSTEM_PROMPT` non-diagnostic rules, scans both patient inputs and AI responses for urgent red-flag symptoms (`containsUrgentKeyword`), attaches `TCMAssessmentResult.STANDARD_DISCLAIMER`, and displays a mandatory disclaimer gate before entering the assistant.

### Responsive UI & Offline Resilience

All five AI-facing Swing screens (`GuiPatientPanel`, `GuiReportsPanel`, `GuiHealthImagePanel`, `GuiHealthHistoryPanel`, and `GuiTCMAssistantPanel`) execute requests off the Event Dispatch Thread using `SwingWorker`. Failures are handled via `AIServiceException` / `TCMAnalysisException` with offline fallback messages or Demo Mode results, and all live interactions are logged to `logs/ai_log.txt`.
