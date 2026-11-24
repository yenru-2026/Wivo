/** Thrown when the user id does not exist or the password is wrong. */
public class LoginFailedException extends PillBoxException {

    public LoginFailedException(String message) {
        super(message);
    }
}
