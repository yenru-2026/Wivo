import java.awt.BorderLayout;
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
 * Login screen (GUI phase, Member 1).
 *
 * Calls the existing controller.login(String id, String password) which
 * returns the logged-in User (Patient or Caregiver) or throws
 * LoginFailedException. No password or user logic here - the GUI only
 * gathers input, calls the backend and reacts to the result.
 */
public class GuiLoginPanel extends JPanel {

    private final GuiMain app;
    private final JTextField idField = GuiTheme.textField(16);
    private final JPasswordField pwField = GuiTheme.passwordField(16);
    private final JLabel errorLabel = new JLabel(" ", JLabel.CENTER);

    public GuiLoginPanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        JLabel title = GuiTheme.title("Log in");
        title.setAlignmentX(CENTER_ALIGNMENT);
        add(Box.createVerticalStrut(24));
        add(title);
        add(Box.createVerticalStrut(4));
        JLabel sub = GuiTheme.hint("Use your patient or caregiver id, e.g. P001 or C001");
        sub.setAlignmentX(CENTER_ALIGNMENT);
        add(sub);
        add(Box.createVerticalStrut(18));

        // ---- form card ----
        JPanel card = GuiTheme.card(400, 220);
        card.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0; card.add(GuiTheme.label("User id"), gbc);
        gbc.gridx = 1; gbc.gridy = 0; card.add(idField, gbc);
        gbc.gridx = 0; gbc.gridy = 1; card.add(GuiTheme.label("Password"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; card.add(pwField, gbc);

        errorLabel.setFont(GuiTheme.SMALL_FONT);
        errorLabel.setForeground(GuiTheme.ERROR);
        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 2;
        card.add(errorLabel, gbc);
        add(card);

        add(Box.createVerticalStrut(16));

        // ---- buttons ----
        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        JButton login = GuiTheme.primaryButton("Log in");
        login.setPreferredSize(new java.awt.Dimension(180, 42));
        login.addActionListener(e -> doLogin());
        JButton back = GuiTheme.secondaryButton("Back");
        back.addActionListener(e -> app.showScreen(GuiMain.WELCOME));
        buttons.add(back);
        buttons.add(Box.createHorizontalStrut(12));
        buttons.add(login);
        add(buttons);

        add(Box.createVerticalGlue());
    }

    /** Calls controller.login(); success opens the user's dashboard (M2/M3). */
    private void doLogin() {
        String id = idField.getText().trim();
        String pw = new String(pwField.getPassword());
        if (id.isEmpty() || pw.isEmpty()) {
            showError("Please fill in both your id and password.");
            return;
        }
        try {
            User user = app.getController().login(id, pw);
            // Route to the right dashboard: patient (M2) or caregiver (M3).
            app.openDashboardFor(user);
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
        errorLabel.setText(" ");
    }

    @Override
    public void addNotify() {
        super.addNotify();
        clearForm();   // reset the form whenever the card is re-shown
    }
}
