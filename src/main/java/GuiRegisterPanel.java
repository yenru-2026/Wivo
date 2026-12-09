import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/**
 * Caregiver self-registration screen styled in the Clinical Calm Bento UI.
 *
 * Refreshes the auto-generated caregiver ID and clears form fields every time
 * the screen is opened via refresh() (fixing the stale addNotify()-only bug).
 */
public class GuiRegisterPanel extends JPanel {

    private final GuiMain app;
    private final JLabel idBadge = GuiTheme.pillBadge(
            "C001", new Color(0xE1, 0xF0, 0xEF), GuiTheme.PRIMARY);
    private final JTextField nameField = GuiTheme.textField(16);
    private final JTextField usernameField = GuiTheme.textField(16);
    private final JPasswordField pwField = GuiTheme.passwordField(16);
    private final JCheckBox showPw = new JCheckBox("Show password");
    private final JTextField phoneField = GuiTheme.textField(16);
    private final JLabel errorLabel = new JLabel(" ", JLabel.CENTER);

    public GuiRegisterPanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        add(Box.createVerticalStrut(6));
        add(GuiTheme.pageHeader("Register Caregiver Account",
                "Create a caregiver profile to manage linked patients and medications",
                "<  Back", e -> app.goBackOr(GuiMain.WELCOME)));
        add(Box.createVerticalStrut(16));

        JPanel card = GuiTheme.card();
        card.setPreferredSize(new Dimension(480, 350));
        card.setMaximumSize(new Dimension(500, 370));
        card.setAlignmentX(CENTER_ALIGNMENT);
        card.setLayout(new GridBagLayout());

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 8, 6, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0; card.add(GuiTheme.label("Assigned ID (auto-generated)"), gbc);
        JPanel idWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        idWrap.setOpaque(false);
        idWrap.add(idBadge);
        gbc.gridx = 1; gbc.gridy = 0; card.add(idWrap, gbc);

        gbc.gridx = 0; gbc.gridy = 1; card.add(GuiTheme.label("Full name"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; card.add(nameField, gbc);

        gbc.gridx = 0; gbc.gridy = 2; card.add(GuiTheme.label("Username (unique, 3-10 chars)"), gbc);
        gbc.gridx = 1; gbc.gridy = 2; card.add(usernameField, gbc);

        gbc.gridx = 0; gbc.gridy = 3; card.add(GuiTheme.label("Password (min 4 chars)"), gbc);
        gbc.gridx = 1; gbc.gridy = 3; card.add(pwField, gbc);

        showPw.setFont(GuiTheme.SMALL_FONT);
        showPw.setOpaque(false);
        showPw.setForeground(GuiTheme.TEXT_MUTED);
        showPw.addActionListener(e -> pwField.setEchoChar(showPw.isSelected() ? (char) 0 : '*'));
        gbc.gridx = 1; gbc.gridy = 4; card.add(showPw, gbc);

        gbc.gridx = 0; gbc.gridy = 5; card.add(GuiTheme.label("Phone (e.g. 012-3456789)"), gbc);
        gbc.gridx = 1; gbc.gridy = 5; card.add(phoneField, gbc);

        errorLabel.setFont(GuiTheme.SMALL_FONT);
        errorLabel.setForeground(GuiTheme.ERROR);
        gbc.gridx = 0; gbc.gridy = 6; gbc.gridwidth = 2;
        card.add(errorLabel, gbc);
        add(card);

        add(Box.createVerticalStrut(16));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        buttons.setOpaque(false);
        buttons.setMaximumSize(new Dimension(500, 48));
        JButton back = GuiTheme.pillButton(
                "<  Back", GuiTheme.CARD, GuiTheme.TEXT_DARK, GuiTheme.BORDER);
        back.addActionListener(e -> app.goBackOr(GuiMain.WELCOME));
        JButton register = GuiTheme.macaronButton("Create Account", GuiTheme.ButtonTone.LIGHT_LAVENDER);
        register.setPreferredSize(new Dimension(190, 38));
        register.addActionListener(e -> doRegister());
        buttons.add(back);
        buttons.add(register);
        add(buttons);

        add(Box.createVerticalGlue());
    }

    /** Called by GuiMain whenever REGISTER is opened so the auto-ID and fields stay fresh. */
    public void refresh() {
        clearForm();
    }

    private String nextCaregiverId() {
        for (int n = 1; n <= 999; n++) {
            String candidate = String.format("C%03d", n);
            if (app.getController().findPatient(candidate) == null
                    && app.getController().findCaregiver(candidate) == null) {
                return candidate;
            }
        }
        return null;
    }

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

    private void doRegister() {
        String id = nextCaregiverId();
        if (id == null) {
            showError("No free caregiver IDs left.");
            return;
        }
        String name = nameField.getText().trim();
        String username = usernameField.getText().trim();
        String pw = new String(pwField.getPassword());
        String phone = phoneField.getText().trim();

        if (!InputHelper.isValidName(name)) {
            showError("Name cannot be empty and must not contain '|'.");
            return;
        }
        if (!InputHelper.isValidId(username)) {
            showError("Username must be 3-10 letters/digits with no spaces or '|'.");
            return;
        }
        if (app.getController().findUserByLogin(username) != null) {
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
            showError("ID " + id + " is already used.");
            return;
        }

        Caregiver c = new Caregiver(id, name, pw, phone);
        if (app.getController().addCaregiver(c)) {
            c.setUsername(username);
            app.getController().saveAll();
            clearForm();
            GuiDialog.showSuccess(this, "Registration Successful",
                    "Caregiver account created.\n\nYour username: " + username
                            + "\nYour ID (for reference): " + id
                            + "\n(Log in with your username and password.)");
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
        idBadge.setText(next == null ? "-" : next);
        nameField.setText("");
        usernameField.setText("");
        pwField.setText("");
        showPw.setSelected(false);
        pwField.setEchoChar('*');
        phoneField.setText("");
        errorLabel.setText(" ");
    }
}
