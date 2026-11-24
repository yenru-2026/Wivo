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

    /** Creates a user with the given id, name and password. */
    public User(String id, String name, String password) {
        this.id = id;
        this.name = name;
        this.password = password;
    }

    public String getId() { return id; }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public String getPassword() { return password; }

    public void setPassword(String password) { this.password = password; }

    /** Returns true if the typed password matches this user's password. */
    public boolean checkPassword(String input) {
        return password.equals(input);
    }

    /** Returns the role text saved in users.txt, e.g. PATIENT or CAREGIVER. */
    public abstract String getRole();

    /** Shows this user's own text menu. Each subclass provides a different menu. */
    public abstract void showMenu(PillBoxController controller);
}
