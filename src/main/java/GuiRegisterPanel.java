import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/**
 * Caregiver self-registration screen (GUI phase, Member 1).
 *
 * The id is GENERATED automatically (next free C00x based on the users
 * already loaded in the controller - existing backend lookups only), the
 * password is masked with a show-password checkbox, and the new caregiver
 * is persisted immediately via controller.saveAll() (the existing
 * FileManager mechanism), so it survives restarts and crashes.
 * Field validation reuses InputHelper, exactly like the console version.
 */
public class GuiRegisterPanel extends JPanel {

    private final GuiMain app;
    private final JLabel idLabel = new JLabel("C001");
    private final JTextField nameField = GuiTheme.textField(14);
    private final JTextField usernameField = GuiTheme.textField(14);
    private final JPasswordField pwField = GuiTheme.passwordField(14);
    private final JCheckBox showPw = new JCheckBox("Show password");
    private final JTextField phoneField = GuiTheme.textField(14);
    private final JLabel errorLabel = new JLabel(" ", JLabel.CENTER);

    public GuiRegisterPanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        JLabel title = GuiTheme.title("Register caregiver account");
        title.setAlignmentX(CENTER_ALIGNMENT);
        add(Box.createVerticalStrut(20));
        add(title);
        add(Box.createVerticalStrut(16));

        JPanel card = GuiTheme.card(420, 330);
        card.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        idLabel.setFont(GuiTheme.BODY_FONT);
        idLabel.setForeground(GuiTheme.TEXT_DARK);
        gbc.gridx = 0; gbc.gridy = 0; card.add(GuiTheme.label("Your id (auto-generated)"), gbc);
        gbc.gridx = 1; gbc.gridy = 0; card.add(idLabel, gbc);
        gbc.gridx = 0; gbc.gridy = 1; card.add(GuiTheme.label("Full name"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; card.add(nameField, gbc);
        gbc.gridx = 0; gbc.gridy = 2; card.add(GuiTheme.label("Username (for login, unique)"), gbc);
        gbc.gridx = 1; gbc.gridy = 2; card.add(usernameField, gbc);
        gbc.gridx = 0; gbc.gridy = 3; card.add(GuiTheme.label("Password (min 4 chars)"), gbc);
        gbc.gridx = 1; gbc.gridy = 3; card.add(pwField, gbc);

        showPw.setFont(GuiTheme.SMALL_FONT);
        showPw.setOpaque(false);
        showPw.setForeground(GuiTheme.TEXT_MUTED);
        showPw.addActionListener(e -> {
            pwField.setEchoChar(showPw.isSelected() ? (char) 0 : '*');
        });
        gbc.gridx = 1; gbc.gridy = 4; card.add(showPw, gbc);

        gbc.gridx = 0; gbc.gridy = 5; card.add(GuiTheme.label("Phone (e.g. 012-3456789)"), gbc);
        gbc.gridx = 1; gbc.gridy = 5; card.add(phoneField, gbc);

        errorLabel.setFont(GuiTheme.SMALL_FONT);
        errorLabel.setForeground(GuiTheme.ERROR);
        gbc.gridx = 0; gbc.gridy = 6; gbc.gridwidth = 2;
        card.add(errorLabel, gbc);
        add(card);

        add(Box.createVerticalStrut(14));

        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        JButton register = GuiTheme.primaryButton("Create account");
        register.setPreferredSize(new Dimension(200, 38));
        register.addActionListener(e -> doRegister());
        JButton back = GuiTheme.secondaryButton("Back");
        back.addActionListener(e -> app.showScreen(GuiMain.WELCOME));
        buttons.add(back);
        buttons.add(Box.createHorizontalStrut(12));
        buttons.add(register);
        add(buttons);

        add(Box.createVerticalGlue());
    }

    @Override
    public void addNotify() {
        super.addNotify();
        clearForm();
    }

    /** Next free caregiver id: P/C numbering already used in the controller. */
    private String nextCaregiverId() {
        for (int n = 1; n <= 999; n++) {
            String candidate = String.format("C%03d", n);
            if (app.getController().findPatient(candidate) == null
                    && app.getController().findCaregiver(candidate) == null) {
                return candidate;
            }
        }
        return null;   // practically unreachable (999 ids)
    }

    /** Next free patient id, used by the caregiver dashboard's register dialog. */
    static String nextPatientId(PillBoxController controller) {
        for (int n = 1; n <= 999; n++) {
            String candidate = String.format("P%03d", n);
            if (controller.findPatient(candidate) == null
                    && controller.findCaregiver(candidate) == null) {
                return candidate;
            }
        }
        return null;
    }

    /** Validates with the existing InputHelper rules, then adds + persists. */
    private void doRegister() {
        String id = nextCaregiverId();
        if (id == null) {
            showError("No free caregiver ids left.");
            return;
        }
        String name = nameField.getText().trim();
        String username = usernameField.getText().trim();
        String pw = new String(pwField.getPassword());
        String phone = phoneField.getText().trim();

        // Same validation helpers as the console version - no duplicated rules.
        if (!InputHelper.isValidName(name)) {
            showError("Name cannot be empty and must not contain '|'.");
            return;
        }
        if (!InputHelper.isValidId(username)) {
            showError("Username must be 3-10 letters/digits with no spaces or '|'.");
            return;
        }
        if (app.getController().findUserByUsername(username) != null) {
            showError("Username '" + username + "' is already taken. Please choose another.");
            return;
        }
        if (!InputHelper.isValidPassword(pw)) {
            showError("Password must be at least 4 characters and must not contain '|'.");
            return;
        }
        if (!InputHelper.isValidPhone(phone)) {
            showError("Phone must look like 012-3456789.");
            return;
        }
        if (app.getController().findPatient(id) != null || app.getController().findCaregiver(id) != null) {
            showError("Id " + id + " is already used.");   // safety net; generator skips used ids
            return;
        }

        Caregiver c = new Caregiver(id, name, pw, phone);
        if (app.getController().addCaregiver(c)) {
            c.setUsername(username);   // chosen login name (id remains the default)
            // Persist IMMEDIATELY through the existing FileManager mechanism so
            // the account survives even if the app is killed without a normal
            // window close (this was the persistence bug).
            app.getController().saveAll();
            clearForm();
            JOptionPane.showMessageDialog(this,
                    "Caregiver account created.\n\nYour username: " + username
                    + "\nYour id (for reference): " + id
                    + "\n(Log in with your username and password.)",
                    "Registration successful", JOptionPane.INFORMATION_MESSAGE);
            app.showScreen(GuiMain.LOGIN);
        } else {
            showError("The system is full, cannot add more caregivers.");
        }
    }

    private void showError(String message) {
        errorLabel.setText(message);
    }

    private void clearForm() {
        String next = nextCaregiverId();
        idLabel.setText(next == null ? "-" : next);
        nameField.setText("");
        usernameField.setText("");
        pwField.setText("");
        showPw.setSelected(false);
        pwField.setEchoChar('*');
        phoneField.setText("");
        errorLabel.setText(" ");
    }
}
