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
 * Login screens styled in the Clinical Calm Bento UI.
 *
 * Two-step login (role selection -> role login form) with consistent top
 * "< Back" navigation, clean Bento card layout, and resetToRoleSelection()
 * so re-entering Login never leaves stale role state or error text.
 */
public class GuiLoginPanel extends JPanel {

    private final GuiMain app;
    private final JPasswordField pwField = GuiTheme.passwordField(16);
    private final JCheckBox showPw = new JCheckBox("Show password");
    private final JLabel idLabel = new JLabel();
    private final JTextField idField = GuiTheme.textField(16);
    private final JLabel errorLabel = new JLabel(" ", JLabel.CENTER);

    private boolean caregiverMode = false;

    public GuiLoginPanel(GuiMain app) {
        this.app = app;
        setOpaque(false);
        buildRoleSelection();
    }

    /** Called by GuiMain whenever LOGIN is opened so stale role/error state resets cleanly. */
    public void resetToRoleSelection() {
        clearForm();
        buildRoleSelection();
    }

    // ---------- step 1: role selection ----------

    private void buildRoleSelection() {
        removeAll();
        caregiverMode = false;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        add(Box.createVerticalStrut(6));
        add(GuiTheme.pageHeader("Log in to Wivo",
                "Choose your account type to continue",
                "<  Back", e -> app.goBackOr(GuiMain.WELCOME)));
        add(Box.createVerticalStrut(24));

        JPanel card = GuiTheme.card();
        card.setPreferredSize(new Dimension(420, 230));
        card.setMaximumSize(new Dimension(440, 250));
        card.setAlignmentX(CENTER_ALIGNMENT);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JLabel prompt = GuiTheme.header("Select your role");
        prompt.setAlignmentX(CENTER_ALIGNMENT);
        card.add(Box.createVerticalStrut(8));
        card.add(prompt);
        card.add(Box.createVerticalStrut(20));

        JButton patientBtn = GuiTheme.macaronButton("Patient Login", GuiTheme.ButtonTone.SAGE_GREEN);
        patientBtn.setPreferredSize(new Dimension(250, 40));
        patientBtn.setMaximumSize(new Dimension(250, 40));
        patientBtn.setAlignmentX(CENTER_ALIGNMENT);
        patientBtn.addActionListener(e -> buildLoginForm(false));
        card.add(patientBtn);
        card.add(Box.createVerticalStrut(12));

        JButton caregiverBtn = GuiTheme.macaronButton("Caregiver Login", GuiTheme.ButtonTone.SOFT_TEAL);
        caregiverBtn.setPreferredSize(new Dimension(250, 40));
        caregiverBtn.setMaximumSize(new Dimension(250, 40));
        caregiverBtn.setAlignmentX(CENTER_ALIGNMENT);
        caregiverBtn.addActionListener(e -> buildLoginForm(true));
        card.add(caregiverBtn);

        add(card);
        add(Box.createVerticalGlue());

        revalidate();
        repaint();
    }

    // ---------- step 2: role-specific login form ----------

    private void buildLoginForm(boolean caregiver) {
        removeAll();
        caregiverMode = caregiver;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        add(Box.createVerticalStrut(6));
        add(GuiTheme.pageHeader(caregiver ? "Caregiver Login" : "Patient Login",
                "Enter your username (or ID) and password",
                "<  Change Role", e -> buildRoleSelection()));
        add(Box.createVerticalStrut(20));

        JPanel card = GuiTheme.card();
        card.setPreferredSize(new Dimension(460, 250));
        card.setMaximumSize(new Dimension(480, 270));
        card.setAlignmentX(CENTER_ALIGNMENT);
        card.setLayout(new GridBagLayout());

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(7, 8, 7, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        idLabel.setFont(GuiTheme.BODY_FONT);
        idLabel.setForeground(GuiTheme.TEXT_MUTED);
        idLabel.setText(caregiver ? "Caregiver username or ID" : "Patient username or ID");
        gbc.gridx = 0; gbc.gridy = 0; card.add(idLabel, gbc);
        gbc.gridx = 1; gbc.gridy = 0; card.add(idField, gbc);

        gbc.gridx = 0; gbc.gridy = 1; card.add(GuiTheme.label("Password"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; card.add(pwField, gbc);

        showPw.setFont(GuiTheme.SMALL_FONT);
        showPw.setOpaque(false);
        showPw.setForeground(GuiTheme.TEXT_MUTED);
        for (java.awt.event.ActionListener l : showPw.getActionListeners()) {
            showPw.removeActionListener(l);
        }
        showPw.addActionListener(e -> togglePasswordMask());
        gbc.gridx = 1; gbc.gridy = 2; card.add(showPw, gbc);

        errorLabel.setFont(GuiTheme.SMALL_FONT);
        errorLabel.setForeground(GuiTheme.ERROR);
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
        card.add(errorLabel, gbc);
        add(card);

        add(Box.createVerticalStrut(16));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        buttons.setOpaque(false);
        buttons.setMaximumSize(new Dimension(480, 48));
        JButton back = GuiTheme.pillButton(
                "<  Back", GuiTheme.CARD, GuiTheme.TEXT_DARK, GuiTheme.BORDER);
        back.addActionListener(e -> buildRoleSelection());
        JButton login = GuiTheme.primaryButton("Log in");
        login.setPreferredSize(new Dimension(170, 38));
        login.addActionListener(e -> doLogin());
        buttons.add(back);
        buttons.add(login);
        add(buttons);

        add(Box.createVerticalGlue());
        clearForm();
        revalidate();
        repaint();
    }

    private void togglePasswordMask() {
        pwField.setEchoChar(showPw.isSelected() ? (char) 0 : '*');
    }

    private void doLogin() {
        String login = idField.getText().trim();
        String pw = new String(pwField.getPassword());
        if (login.isEmpty() || pw.isEmpty()) {
            showError("Please fill in both your username/ID and password.");
            return;
        }
        User resolved = app.getController().findUserByLogin(login);
        if (caregiverMode && resolved instanceof Patient) {
            showError("This is a patient account. Please use Patient Login.");
            return;
        }
        if (!caregiverMode && resolved instanceof Caregiver) {
            showError("This is a caregiver account. Please use Caregiver Login.");
            return;
        }
        try {
            User user = app.getController().login(login, pw);
            app.openDashboardFor(user);
            buildRoleSelection();
            clearForm();
        } catch (LoginFailedException e) {
            showError(e.getMessage());
        }
    }

    private void showError(String message) {
        errorLabel.setText(message);
    }

    private void clearForm() {
        idField.setText("");
        pwField.setText("");
        showPw.setSelected(false);
        pwField.setEchoChar('*');
        errorLabel.setText(" ");
    }
}
