import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/**
 * Login screens (GUI phase, Member 1).
 *
 * Two-step login: first the user picks a role (patient or caregiver), then
 * the role's form appears. Role checking uses the existing backend lookups
 * (controller.findPatient / findCaregiver) BEFORE calling the existing
 * controller.login(id, password); wrong-role and wrong-password errors are
 * shown inline. The password is masked with an optional show-password box.
 */
public class GuiLoginPanel extends JPanel {

    private final GuiMain app;
    private final JPasswordField pwField = GuiTheme.passwordField(16);
    private final JCheckBox showPw = new JCheckBox("Show password");
    private final JLabel idLabel = new JLabel();
    private final JTextField idField = GuiTheme.textField(16);
    private final JLabel errorLabel = new JLabel(" ", JLabel.CENTER);

    /** false = role selection, true = login form for the selected role. */
    private boolean caregiverMode = false;

    public GuiLoginPanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        buildRoleSelection();
    }

    // ---------- step 1: role selection ----------

    private void buildRoleSelection() {
        removeAll();
        caregiverMode = false;

        // ---- heading centred above, button group centred in the content ----
        // GridBagLayout centres the column both horizontally and vertically.
        setLayout(new GridBagLayout());

        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));

        JLabel title = GuiTheme.title("Log in");
        title.setAlignmentX(CENTER_ALIGNMENT);
        column.add(title);
        column.add(Box.createVerticalStrut(20));

        // Buttons sit directly on the cream page background (no white card),
        // stacked vertically with equal spacing, using the shared 200x36
        // dashboard button standard via GuiTheme.menuButton.
        column.add(GuiTheme.menuButton("Patient Login", e -> buildLoginForm(false)));
        column.add(Box.createVerticalStrut(12));
        column.add(GuiTheme.menuButton("Caregiver Login", e -> buildLoginForm(true)));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0; gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.CENTER;
        add(column, gbc);

        // ---- small secondary Back button, separate, below the group ----
        GridBagConstraints gbcBack = new GridBagConstraints();
        gbcBack.gridx = 0; gbcBack.gridy = 1;
        gbcBack.anchor = GridBagConstraints.SOUTH;
        gbcBack.insets = new Insets(16, 0, 8, 0);
        JButton back = GuiTheme.secondaryButton("Back");
        back.setPreferredSize(new Dimension(110, 30));
        back.addActionListener(e -> app.showScreen(GuiMain.WELCOME));
        add(back, gbcBack);

        revalidate();
        repaint();
    }

    /**
     * FlowLayout that wraps to a single column (centred) when the available
     * width is smaller than the two children plus their gap, so narrow windows
     * stack the choices vertically instead of overlapping them.
     * Shared with GuiWelcomePanel for the same responsive behaviour.
     */
    static class WrappingFlowLayout extends FlowLayout {
        WrappingFlowLayout(int hgap, int vgap) {
            super(FlowLayout.CENTER, hgap, vgap);
        }

        @Override
        public Dimension preferredLayoutSize(java.awt.Container target) {
            if (target == null || target.getComponentCount() < 2) {
                return super.preferredLayoutSize(target);
            }
            Dimension first = target.getComponent(0).getPreferredSize();
            Dimension second = target.getComponent(1).getPreferredSize();
            int rowWidth = first.width + second.width + 2 * getHgap();
            int avail = target.getParent() == null ? Integer.MAX_VALUE
                    : Math.max(0, target.getParent().getWidth() - target.getInsets().left - target.getInsets().right);
            if (avail >= rowWidth) {
                // side by side
                int h = Math.max(first.height, second.height) + 2 * getVgap();
                return new Dimension(rowWidth, h);
            }
            // stacked vertically, centred
            return new Dimension(Math.max(first.width, second.width) + 2 * getHgap(),
                    first.height + second.height + 2 * getVgap() + getVgap());
        }

        @Override
        public Dimension minimumLayoutSize(java.awt.Container target) {
            return preferredLayoutSize(target);
        }
    }

    // ---------- step 2: role-specific login form ----------

    private void buildLoginForm(boolean caregiver) {
        removeAll();
        caregiverMode = caregiver;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        JLabel title = GuiTheme.title(caregiver ? "Caregiver Login" : "Patient Login");
        title.setAlignmentX(CENTER_ALIGNMENT);
        add(Box.createVerticalStrut(22));
        add(title);
        add(Box.createVerticalStrut(16));

        JPanel card = GuiTheme.card(400, 210);
        card.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        idLabel.setText(caregiver ? "Caregiver id (e.g. C001)" : "Patient id (e.g. P001)");
        gbc.gridx = 0; gbc.gridy = 0; card.add(idLabel, gbc);
        gbc.gridx = 1; gbc.gridy = 0; card.add(idField, gbc);
        gbc.gridx = 0; gbc.gridy = 1; card.add(GuiTheme.label("Password"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; card.add(pwField, gbc);

        showPw.setFont(GuiTheme.SMALL_FONT);
        showPw.setOpaque(false);
        showPw.setForeground(GuiTheme.TEXT_MUTED);
        showPw.addActionListener(e -> togglePasswordMask());
        gbc.gridx = 1; gbc.gridy = 2; card.add(showPw, gbc);

        errorLabel.setFont(GuiTheme.SMALL_FONT);
        errorLabel.setForeground(GuiTheme.ERROR);
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
        card.add(errorLabel, gbc);
        add(card);

        add(Box.createVerticalStrut(14));

        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        JButton login = GuiTheme.primaryButton("Log in");
        login.addActionListener(e -> doLogin());
        JButton back = GuiTheme.secondaryButton("Back");
        back.addActionListener(e -> buildRoleSelection());
        buttons.add(back);
        buttons.add(Box.createHorizontalStrut(12));
        buttons.add(login);
        add(buttons);

        add(Box.createVerticalGlue());
        clearForm();
        revalidate();
        repaint();
    }

    // ---------- behaviour ----------

    private void togglePasswordMask() {
        if (showPw.isSelected()) {
            pwField.setEchoChar((char) 0);
        } else {
            pwField.setEchoChar('*');
        }
    }

    /** Role check + backend login. */
    private void doLogin() {
        String id = idField.getText().trim();
        String pw = new String(pwField.getPassword());
        if (id.isEmpty() || pw.isEmpty()) {
            showError("Please fill in both your id and password.");
            return;
        }
        // Wrong-role check using the existing backend lookups (no duplicated logic).
        if (caregiverMode && app.getController().findPatient(id) != null) {
            showError("This is a patient id. Please use Patient Login.");
            return;
        }
        if (!caregiverMode && app.getController().findCaregiver(id) != null) {
            showError("This is a caregiver id. Please use Caregiver Login.");
            return;
        }
        try {
            User user = app.getController().login(id, pw);
            app.openDashboardFor(user);
            buildRoleSelection();   // reset for the next login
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
