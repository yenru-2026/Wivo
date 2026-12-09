/**
 * Thrown when an AI Traditional Chinese Medicine analysis request fails
 * (missing API configuration, network failure, HTTP error, or unreadable reply).
 * Extends PillBoxException to match Wivo's existing exception hierarchy.
 */
public class TCMAnalysisException extends PillBoxException {

    public TCMAnalysisException(String message) {
        super(message);
    }
}
