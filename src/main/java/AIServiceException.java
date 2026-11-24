/**
 * Thrown by AIHelper when the AI cannot be used (no key, no internet, bad reply).
 * Owner: Member 4 (AI, logs and reports).
 * Callers must catch it, show a fallback message and keep the program running.
 */
public class AIServiceException extends Exception {

    public AIServiceException(String message) {
        super(message);
    }
}
