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
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Caregiver dashboard (GUI phase, Member 3).
 *
 * A clean MENU of caregiver actions; text results are shown on the shared
 * GuiResultPanel. The simulated-time functions (set day/time, view clock,
 * missed-dose simulation, alarm info) live HERE now - the patient section
 * has no clock controls. Every feature calls an existing controller method:
 *   registerPatient, addMedicine, getStockText, getAlertsText, getDoseLogText,
 *   setSimulatedTime, getDueAlarmText, markMissedDoses,
 *   getCurrentDay/Time (shown via the shared status strip and dialogs).
 */
public class GuiCaregiverPanel extends JPanel {

    private final GuiMain app;
    private Caregiver caregiver;

    private final JLabel headerLabel = new JLabel();

    public GuiCaregiverPanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        headerLabel.setFont(GuiTheme.TITLE_FONT);
        headerLabel.setForeground(GuiTheme.TEXT_DARK);
        headerLabel.setAlignmentX(CENTER_ALIGNMENT);
        add(Box.createVerticalStrut(14));
        add(headerLabel);
        add(Box.createVerticalStrut(16));

        // ---- action menu (wrapping grid; results go to their own page) ----
        JPanel card = GuiTheme.card(460, 300);
        card.setLayout(new java.awt.GridLayout(0, 2, 10, 10));
        card.add(action("Register patient", e -> registerPatientDialog()));
        card.add(action("Add medicine", e -> addMedicineDialog()));
        card.add(action("Medicine stock", e -> showResult("Medicine stock",
                app.getController().getStockText(caregiver))));
        card.add(action("Alerts", e -> showResult("Caregiver alerts",
                app.getController().getAlertsText(caregiver))));
        card.add(action("Dose log", e -> showResult("Dose log",
                app.getController().getDoseLogText(caregiver))));
        card.add(action("Weekly report & AI", e -> openReports()));
        card.add(action("Simulated time", e -> timeDialog()));
        card.add(action("Simulate missed doses", e -> missedDoses()));
        add(card);

        add(Box.createVerticalStrut(14));

        JPanel navRow = new JPanel();
        navRow.setOpaque(false);
        JButton logout = GuiTheme.secondaryButton("Logout");
        logout.addActionListener(e -> app.showScreen(GuiMain.WELCOME));
        navRow.add(logout);
        add(navRow);

        add(Box.createVerticalGlue());
    }

    private JButton action(String text, java.awt.event.ActionListener l) {
        return GuiTheme.menuButton(text, l);
    }

    /** Called by the login screen right after a successful caregiver login. */
    public void openFor(Caregiver c) {
        this.caregiver = c;
        headerLabel.setText("Caregiver: " + c.getName() + " (" + c.getId() + ")");
    }

    private void showResult(String title, String text) {
        app.showResult(title, text, GuiMain.CAREGIVER);
    }

    /** Opens the reports screen for the logged-in caregiver. */
    private void openReports() {
        if (caregiver != null) {
            app.openReportsFor(caregiver);
        }
    }

    // ---------- simulated time functions (moved here from the clock screen) ----------

    /** Dialog to set the simulated day and time; shows alarms that become due. */
    private void timeDialog() {
        JComboBox<String> dayBox = new JComboBox<>(AlarmSchedule.DAYS);
        dayBox.setFont(GuiTheme.BODY_FONT);
        // 15-minute steps for the time dropdown (fine enough for dose windows).
        String[] times = new String[97];
        int t = 0;
        for (int h = 0; h < 24; h++) {
            for (int m = 0; m < 60 && t < 96; m += 15) {
                times[t++] = String.format("%02d:%02d", h, m);
            }
        }
        times[96] = "23:59";
        JComboBox<String> timeBox = new JComboBox<>(times);
        timeBox.setFont(GuiTheme.BODY_FONT);
        dayBox.setSelectedItem(app.getController().getCurrentDay());
        timeBox.setSelectedItem(app.getController().getCurrentTime());

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0; gbc.gridy = 0; form.add(GuiTheme.label("Day"), gbc);
        gbc.gridx = 1; gbc.gridy = 0; form.add(dayBox, gbc);
        gbc.gridx = 0; gbc.gridy = 1; form.add(GuiTheme.label("Time"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; form.add(timeBox, gbc);
        JLabel current = GuiTheme.hint("Current simulated time: "
                + app.getController().getCurrentDay() + " " + app.getController().getCurrentTime());
        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 2;
        form.add(current, gbc);

        int ok = JOptionPane.showConfirmDialog(this, form, "Set simulated day & time",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;

        try {
            String day = (String) dayBox.getSelectedItem();
            String time = (String) timeBox.getSelectedItem();
            app.getController().setSimulatedTime(day, time);
            app.refreshClock();
            String alarms = app.getController().getDueAlarmText();
            if (alarms == null || alarms.isEmpty()) {
                infoDialog("Simulated time",
                        "Time set to " + day + " " + time + ".\nNo dose is due right now.");
            } else {
                app.showResult("Alarms due", alarms, GuiMain.CAREGIVER);
            }
        } catch (InvalidInputException e) {
            errorDialog("Simulated time", e.getMessage());
        }
    }

    /** Runs the missed-dose simulation and shows the result on the result page. */
    private void missedDoses() {
        String result = app.getController().markMissedDoses();
        app.showResult("Missed-dose simulation", result, GuiMain.CAREGIVER);
        app.refreshClock();
    }

    // ---------- dialogs: gather input, delegate to controller ----------

    /**
     * Register patient form - the id is auto-generated (next free P00x from
     * the controller's existing data). Calls controller.registerPatient(...);
     * the backend validates everything and throws InvalidInputException
     * with a friendly message when something is wrong.
     */
    private void registerPatientDialog() {
        String generatedId = GuiRegisterPanel.nextPatientId(app.getController());
        if (generatedId == null) {
            errorDialog("Register patient", "No free patient ids left.");
            return;
        }

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField name = GuiTheme.textField(12);
        JPasswordField pw = GuiTheme.passwordField(12);
        pw.setEchoChar('*');   // display asterisks, not the look-and-feel default
        // Dropdown with exactly the three alarm modes the backend accepts
        // (validated in registerPatient/Patient.setAlarmMode); LOUD is the
        // default the demo data and the console version use.
        JComboBox<String> alarmMode = new JComboBox<>(
                new String[]{"LOUD", "VIBRATE", "BOTH"});
        alarmMode.setFont(GuiTheme.BODY_FONT);
        alarmMode.setBackground(GuiTheme.CARD);
        alarmMode.setForeground(GuiTheme.TEXT_DARK);

        JLabel idShow = new JLabel(generatedId);
        idShow.setFont(GuiTheme.BODY_FONT);
        gbc.gridx = 0; gbc.gridy = 0; form.add(GuiTheme.label("Patient id (auto-generated)"), gbc);
        gbc.gridx = 1; gbc.gridy = 0; form.add(idShow, gbc);
        gbc.gridx = 0; gbc.gridy = 1; form.add(GuiTheme.label("Patient name"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; form.add(name, gbc);
        gbc.gridx = 0; gbc.gridy = 2; form.add(GuiTheme.label("Password (min 4 chars)"), gbc);
        gbc.gridx = 1; gbc.gridy = 2; form.add(pw, gbc);
        gbc.gridx = 0; gbc.gridy = 3; form.add(GuiTheme.label("Alarm mode"), gbc);
        gbc.gridx = 1; gbc.gridy = 3; form.add(alarmMode, gbc);

        int ok = JOptionPane.showConfirmDialog(this, form,
                "Register patient", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;

        try {
            String result = app.getController().registerPatient(caregiver, generatedId,
                    name.getText().trim(), new String(pw.getPassword()),
                    (String) alarmMode.getSelectedItem());
            JOptionPane.showMessageDialog(this,
                    result + "\n\nPatient id: " + generatedId
                    + "\n(Use it with the password to log in as this patient.)",
                    "Patient registered", JOptionPane.INFORMATION_MESSAGE);
        } catch (PillBoxException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Registration failed",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Add medicine form. The patient is chosen from a dropdown of this
     * caregiver's linked patients (P001 - Ali format), and the medicine id is
     * auto-generated by the backend (controller.nextMedicineId()) with
     * gap-safe global uniqueness. Calls controller.addMedicine(...); all
     * other validation and limits (formats, stock, capacity, uniqueness
     * re-check) still live in the backend.
     */
    private void addMedicineDialog() {
        // Guard: no linked patients -> nothing to register a medicine for.
        if (caregiver == null || caregiver.getPatientCount() == 0) {
            errorDialog("Add medicine",
                    "You have no registered patients yet.\nRegister a patient first.");
            return;
        }

        // Dropdown entries: only this caregiver's linked patients, using the
        // backend's actual ids and names ("P001 - Ali").
        String[] patientOptions = new String[caregiver.getPatientCount()];
        String[] patientIds = new String[caregiver.getPatientCount()];
        for (int i = 0; i < caregiver.getPatientCount(); i++) {
            String pid = caregiver.getPatientId(i);
            Patient p = app.getController().findPatient(pid);
            String pname = (p == null) ? pid : p.getName();
            patientIds[i] = pid;
            patientOptions[i] = pid + " - " + pname;
        }
        JComboBox<String> patientBox = new JComboBox<>(patientOptions);
        patientBox.setFont(GuiTheme.BODY_FONT);
        patientBox.setBackground(GuiTheme.CARD);
        patientBox.setForeground(GuiTheme.TEXT_DARK);

        // Auto-generated medicine id (gap-safe, globally unique; re-checked
        // by the backend before storing).
        String generatedMedId = app.getController().nextMedicineId();
        if (generatedMedId == null) {
            errorDialog("Add medicine", "No free medicine ids left.");
            return;
        }
        JLabel medIdShow = new JLabel(generatedMedId);
        medIdShow.setFont(GuiTheme.BODY_FONT);
        medIdShow.setForeground(GuiTheme.TEXT_DARK);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField name = GuiTheme.textField(10);
        JTextField dose = GuiTheme.textField(10);
        JTextField time = new JTextField("08:00", 10);
        JTextField days = new JTextField("DAILY", 10);
        JTextField stock = new JTextField("10", 10);
        JTextField remarks = GuiTheme.textField(10);

        gbc.gridx = 0; gbc.gridy = 0; form.add(GuiTheme.label("Patient"), gbc);
        gbc.gridx = 1; gbc.gridy = 0; form.add(patientBox, gbc);
        gbc.gridx = 0; gbc.gridy = 1; form.add(GuiTheme.label("Medicine id (auto-generated)"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; form.add(medIdShow, gbc);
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

        // Map the selected dropdown row back to the real patient id.
        int selected = patientBox.getSelectedIndex();
        String patientId = patientIds[selected];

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
                    patientId, generatedMedId,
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

    // ---------- small helpers ----------

    private void infoDialog(String title, String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.INFORMATION_MESSAGE);
    }

    private void errorDialog(String title, String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.ERROR_MESSAGE);
    }
}
