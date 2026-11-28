import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/**
 * Caregiver self-registration screen (GUI phase, Member 1).
 *
 * Backend note: caregiver registration is performed exactly like
 * ConsoleApp.registerAccount() does - the backend currently has this logic
 * only in the console UI (validated with InputHelper.isValidId/isValidName/
 * isValidPassword/isValidPhone, uniqueness via controller.findPatient/
 * findCaregiver, insert via controller.addCaregiver). Those existing public
 * methods are reused here; nothing is re-implemented and the backend is not
 * modified. (Registering a PATIENT is done by a caregiver from M3's screen
 * using controller.registerPatient(...).)
 */
public class GuiRegisterPanel extends JPanel {

    private final GuiMain app;
    private final JTextField idField = GuiTheme.textField(14);
    private final JTextField nameField = GuiTheme.textField(14);
    private final JPasswordField pwField = GuiTheme.passwordField(14);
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
        add(Box.createVerticalStrut(4));
        JLabel sub = GuiTheme.hint("Caregivers set up medicines and monitor patients");
        sub.setAlignmentX(CENTER_ALIGNMENT);
        add(sub);
        add(Box.createVerticalStrut(14));

        JPanel card = GuiTheme.card(420, 290);
        card.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0; card.add(GuiTheme.label("Id (e.g. C002)"), gbc);
        gbc.gridx = 1; gbc.gridy = 0; card.add(idField, gbc);
        gbc.gridx = 0; gbc.gridy = 1; card.add(GuiTheme.label("Full name"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; card.add(nameField, gbc);
        gbc.gridx = 0; gbc.gridy = 2; card.add(GuiTheme.label("Password (min 4 chars)"), gbc);
        gbc.gridx = 1; gbc.gridy = 2; card.add(pwField, gbc);
        gbc.gridx = 0; gbc.gridy = 3; card.add(GuiTheme.label("Phone (e.g. 012-3456789)"), gbc);
        gbc.gridx = 1; gbc.gridy = 3; card.add(phoneField, gbc);

        errorLabel.setFont(GuiTheme.SMALL_FONT);
        errorLabel.setForeground(GuiTheme.ERROR);
        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 2;
        card.add(errorLabel, gbc);
        add(card);

        add(Box.createVerticalStrut(14));

        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        JButton register = GuiTheme.primaryButton("Create account");
        register.setPreferredSize(new Dimension(200, 42));
        register.addActionListener(e -> doRegister());
        JButton back = GuiTheme.secondaryButton("Back");
        back.addActionListener(e -> app.showScreen(GuiMain.WELCOME));
        buttons.add(back);
        buttons.add(Box.createHorizontalStrut(12));
        buttons.add(register);
        add(buttons);

        add(Box.createVerticalGlue());
    }

    /** Validates with the existing InputHelper rules, then calls controller.addCaregiver. */
    private void doRegister() {
        String id = idField.getText().trim().toUpperCase();
        String name = nameField.getText().trim();
        String pw = new String(pwField.getPassword());
        String phone = phoneField.getText().trim();

        // Same validation sequence as the console version, using the same helpers.
        if (!InputHelper.isValidId(id)) {
            showError("Id must be 3-10 letters/digits, e.g. C002.");
            return;
        }
        if (!InputHelper.isValidName(name)) {
            showError("Name cannot be empty and must not contain '|'.");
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
            showError("Id " + id + " is already used.");
            return;
        }

        Caregiver c = new Caregiver(id, name, pw, phone);
        if (app.getController().addCaregiver(c)) {
            clearForm();
            JOptionPane.showMessageDialog(this,
                    "Caregiver account " + id + " created.\nYou can now log in.",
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
        idField.setText("");
        nameField.setText("");
        pwField.setText("");
        phoneField.setText("");
        errorLabel.setText(" ");
    }

    @Override
    public void addNotify() {
        super.addNotify();
        clearForm();
    }
}
