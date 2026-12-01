/**
 * Abstract parent of every system user.
 * Owner: Member 2 (Users and menus).
 * Patient and Caregiver extend this class and override showMenu(),
 * which demonstrates inheritance and polymorphism.
 */
public abstract class User {

    protected String id;
    protected String name;
    protected String password;
    /** Chosen login name; defaults to the system id for accounts created
     *  before usernames existed (file migration handles this). */
    protected String username;

    /** Creates a user with the given id, name and password.
     *  The username defaults to the id (setUsername overrides it). */
    public User(String id, String name, String password) {
        this.id = id;
        this.name = name;
        this.password = password;
        this.username = id;
    }

    public String getId() { return id; }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public String getPassword() { return password; }

    public void setPassword(String password) { this.password = password; }

    /** The name the user logs in with (id by default for legacy accounts). */
    public String getUsername() { return username; }

    public void setUsername(String username) { this.username = username; }

    /** True if the given login matches this user's username OR system id. */
    public boolean matchesLogin(String login) {
        return username.equals(login) || id.equals(login);
    }

    /** Returns true if the typed password matches this user's password. */
    public boolean checkPassword(String input) {
        return password.equals(input);
    }

    /** Returns the role text saved in users.txt, e.g. PATIENT or CAREGIVER. */
    public abstract String getRole();

    /** Shows this user's own text menu. Each subclass provides a different menu. */
    public abstract void showMenu(PillBoxController controller);
}
