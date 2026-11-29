import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Caregiver dashboard (GUI phase, Member 3).
 *
 * Shows after login when the User is a Caregiver. Every feature calls an
 * existing controller method; validation happens in the backend and comes
 * back as InvalidInputException, which this screen shows as error dialogs:
 *   registerPatient, addMedicine, getStockText, getAlertsText, getDoseLogText.
 * Weekly report / AI summary buttons jump to M4's screen (GuiReportsPanel).
 */
public class GuiCaregiverPanel extends JPanel {

    private final GuiMain app;
    private Caregiver caregiver;

    private final JLabel headerLabel = new JLabel();
    private final JTextArea contentArea = new JTextArea(13, 36);

    public GuiCaregiverPanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        headerLabel.setFont(GuiTheme.TITLE_FONT);
        headerLabel.setForeground(GuiTheme.TEXT_DARK);
        headerLabel.setAlignmentX(CENTER_ALIGNMENT);
        add(Box.createVerticalStrut(14));
        add(headerLabel);
        add(Box.createVerticalStrut(4));
        JLabel sub = GuiTheme.hint("Caregiver app - patients, medicines, alerts and logs");
        sub.setAlignmentX(CENTER_ALIGNMENT);
        add(sub);
        add(Box.createVerticalStrut(12));

        // ---- content card ----
        JPanel card = GuiTheme.card(470, 300);
        card.setLayout(new BorderLayout());
        contentArea.setEditable(false);
        contentArea.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        contentArea.setBackground(GuiTheme.BACKGROUND);
        contentArea.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        contentArea.setLineWrap(true);
        contentArea.setWrapStyleWord(true);
        JScrollPane scroll = new JScrollPane(contentArea);
        scroll.setBorder(BorderFactory.createLineBorder(new Color(0xC9, 0xD4, 0xDE), 1, true));
        card.add(scroll, BorderLayout.CENTER);
        add(card);

        add(Box.createVerticalStrut(12));

        // ---- action rows (wrap via GridLayout so narrow windows re-flow) ----
        JPanel rows = new JPanel(new java.awt.GridLayout(0, 2, 10, 10));
        rows.setOpaque(false);
        rows.add(action("Register patient", e -> registerPatientDialog()));
        rows.add(action("Add medicine", e -> addMedicineDialog()));
        rows.add(action("Medicine stock", e -> show(app.getController().getStockText(caregiver))));
        rows.add(action("Alerts", e -> show(app.getController().getAlertsText(caregiver))));
        rows.add(action("Dose log", e -> show(app.getController().getDoseLogText(caregiver))));
        rows.add(action("Weekly report & AI", e -> openReports()));
        rows.setMaximumSize(new java.awt.Dimension(480, Integer.MAX_VALUE));
        add(rows);

        add(Box.createVerticalStrut(10));

        JPanel navRow = new JPanel();
        navRow.setOpaque(false);
        JButton logout = GuiTheme.secondaryButton("Logout");
        logout.addActionListener(e -> app.showScreen(GuiMain.WELCOME));
        navRow.add(logout);
        add(navRow);

        add(Box.createVerticalGlue());
    }

    /** Opens the reports screen for the logged-in caregiver. */
    private void openReports() {
        if (caregiver != null) {
            app.openReportsFor(caregiver);
        }
    }

    private JPanel buttonRow() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.X_AXIS));
        return p;
    }

    private JButton action(String text, java.awt.event.ActionListener l) {
        JButton b = GuiTheme.primaryButton(text);
        b.setPreferredSize(new Dimension(150, 38));
        b.setMaximumSize(new Dimension(160, 38));
        b.addActionListener(l);
        return b;
    }

    /** Called by the login screen right after a successful caregiver login. */
    public void openFor(Caregiver c) {
        this.caregiver = c;
        headerLabel.setText("Caregiver: " + c.getName() + " (" + c.getId() + ")");
        show("Select an action to view or manage your patients.");
    }

    private void show(String text) {
        contentArea.setText(text);
        contentArea.setCaretPosition(0);
    }

    // ---------- dialogs: gather input, delegate to controller ----------

    /**
     * Register patient form. Calls controller.registerPatient(c, id, name,
     * password, alarmMode) - the backend validates everything and throws
     * InvalidInputException with a friendly message when something is wrong.
     */
    private void registerPatientDialog() {
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField id = GuiTheme.textField(12);
        JTextField name = GuiTheme.textField(12);
        JTextField pw = GuiTheme.passwordField(12) instanceof JTextField ? new JTextField(12) : new JTextField(12);
        JTextField alarmMode = new JTextField("LOUD", 12);

        gbc.gridx = 0; gbc.gridy = 0; form.add(GuiTheme.label("New patient id (e.g. P002)"), gbc);
        gbc.gridx = 1; gbc.gridy = 0; form.add(id, gbc);
        gbc.gridx = 0; gbc.gridy = 1; form.add(GuiTheme.label("Patient name"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; form.add(name, gbc);
        gbc.gridx = 0; gbc.gridy = 2; form.add(GuiTheme.label("Password (min 4 chars)"), gbc);
        gbc.gridx = 1; gbc.gridy = 2; form.add(pw, gbc);
        gbc.gridx = 0; gbc.gridy = 3; form.add(GuiTheme.label("Alarm mode (LOUD/VIBRATE/BOTH)"), gbc);
        gbc.gridx = 1; gbc.gridy = 3; form.add(alarmMode, gbc);

        int ok = JOptionPane.showConfirmDialog(this, form,
                "Register patient", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;

        try {
            String result = app.getController().registerPatient(caregiver,
                    id.getText().trim(), name.getText().trim(),
                    pw.getText(), alarmMode.getText().trim().toUpperCase());
            JOptionPane.showMessageDialog(this, result, "Patient registered",
                    JOptionPane.INFORMATION_MESSAGE);
        } catch (PillBoxException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Registration failed",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Add medicine form. Calls controller.addMedicine(c, patientId, medId, name,
     * dose, time, days, stock, remarks) - all validation and limits live in the
     * backend (per-patient + global medicine-id uniqueness, HH:mm and day-list
     * formats, stock >= 0, list capacity).
     */
    private void addMedicineDialog() {
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField patientId = GuiTheme.textField(10);
        JTextField medId = GuiTheme.textField(10);
        JTextField name = GuiTheme.textField(10);
        JTextField dose = GuiTheme.textField(10);
        JTextField time = new JTextField("08:00", 10);
        JTextField days = new JTextField("DAILY", 10);
        JTextField stock = new JTextField("10", 10);
        JTextField remarks = GuiTheme.textField(10);

        gbc.gridx = 0; gbc.gridy = 0; form.add(GuiTheme.label("Patient id"), gbc);
        gbc.gridx = 1; gbc.gridy = 0; form.add(patientId, gbc);
        gbc.gridx = 0; gbc.gridy = 1; form.add(GuiTheme.label("Medicine id (e.g. M010)"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; form.add(medId, gbc);
        gbc.gridx = 0; gbc.gridy = 2; form.add(GuiTheme.label("Medicine name"), gbc);
        gbc.gridx = 1; gbc.gridy = 2; form.add(name, gbc);
        gbc.gridx = 0; gbc.gridy = 3; form.add(GuiTheme.label("Dose (e.g. 500mg)"), gbc);
        gbc.gridx = 1; gbc.gridy = 3; form.add(dose, gbc);
        gbc.gridx = 0; gbc.gridy = 4; form.add(GuiTheme.label("Time (HH:mm)"), gbc);
        gbc.gridx = 1; gbc.gridy = 4; form.add(time, gbc);
        gbc.gridx = 0; gbc.gridy = 5; form.add(GuiTheme.label("Days (DAILY or MON,WED)"), gbc);
        gbc.gridx = 1; gbc.gridy = 5; form.add(days, gbc);
        gbc.gridx = 0; gbc.gridy = 6; form.add(GuiTheme.label("Stock (pills)"), gbc);
        gbc.gridx = 1; gbc.gridy = 6; form.add(stock, gbc);
        gbc.gridx = 0; gbc.gridy = 7; form.add(GuiTheme.label("Remarks (optional)"), gbc);
        gbc.gridx = 1; gbc.gridy = 7; form.add(remarks, gbc);

        int ok = JOptionPane.showConfirmDialog(this, form,
                "Add medicine", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;

        int stockValue;
        try {
            stockValue = Integer.parseInt(stock.getText().trim());
        } catch (NumberFormatException nfe) {
            JOptionPane.showMessageDialog(this, "Stock must be a whole number.",
                    "Invalid input", JOptionPane.ERROR_MESSAGE);
            return;
        }

        try {
            String result = app.getController().addMedicine(caregiver,
                    patientId.getText().trim(), medId.getText().trim(),
                    name.getText().trim(), dose.getText().trim(),
                    time.getText().trim(), days.getText().trim(),
                    stockValue, remarks.getText().trim());
            JOptionPane.showMessageDialog(this, result, "Medicine added",
                    JOptionPane.INFORMATION_MESSAGE);
        } catch (PillBoxException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Could not add medicine",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}
