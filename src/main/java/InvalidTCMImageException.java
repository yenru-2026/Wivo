/**
 * Thrown when an uploaded image for Tongue, Facial Complexion, or Wound
 * assessment fails validation (unsupported format, oversized file, corrupted
 * content, or dimensions too small for visual observation).
 * Extends PillBoxException to match Wivo's existing exception hierarchy.
 */
public class InvalidTCMImageException extends PillBoxException {

    public InvalidTCMImageException(String message) {
        super(message);
    }
}
