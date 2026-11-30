import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

/**
 * Patient dashboard (GUI phase, Member 2).
 *
 * A clean MENU of patient actions; every result is shown on the shared
 * GuiResultPanel card (or a small dialog for confirmations), not in a
 * reserved empty box on this screen. All features call existing controller
 * methods; nothing is re-implemented:
 *   getScheduleText, confirmDose, skipDose, getHistoryText, pressEmergency,
 *   getHabitTipsText (via SwingWorker - the AI call can block for seconds).
 * Alarm mode uses Patient.getAlarmMode()/setAlarmMode() (setAlarmMode safely
 * ignores values that are not LOUD/VIBRATE/BOTH; the dialog offers only those).
 * No simulated-time controls here - those belong to the caregiver section.
 */
public class GuiPatientPanel extends JPanel {

    private final GuiMain app;
    private Patient patient;

    private final JLabel headerLabel = new JLabel();

    public GuiPatientPanel(GuiMain app) {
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
        JPanel card = GuiTheme.card(460, 260);
        card.setLayout(new java.awt.GridLayout(0, 2, 10, 10));
        card.add(action("View today's schedule", e -> showSchedule()));
        card.add(action("Check dose history", e -> showHistory()));
        card.add(action("Confirm dose taken", e -> confirmDose()));
        card.add(action("Skip dose", e -> skipDose()));
        card.add(action("Habit tips (AI)", e -> askHabitTips()));
        card.add(action("Emergency", e -> emergency()));
        card.add(action("Alarm mode", e -> changeAlarmMode()));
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

    /** Called by the login screen right after a successful patient login. */
    public void openFor(Patient p) {
        this.patient = p;
        headerLabel.setText("Patient: " + p.getName() + " (" + p.getId() + ")");
    }

    // ---------- feature actions (all delegate to the controller) ----------

    private void showSchedule() {
        app.showResult("Today's schedule",
                app.getController().getScheduleText(patient), GuiMain.PATIENT);
    }

    private void showHistory() {
        app.showResult("Dose history",
                app.getController().getHistoryText(patient), GuiMain.PATIENT);
    }

    private void confirmDose() {
        String medId = askMedId("Confirm dose", "Medicine id to confirm (e.g. M001):");
        if (medId == null) return;
        try {
            String result = app.getController().confirmDose(patient, medId);
            infoDialog("Dose confirmed", result);
            app.refreshClock();
        } catch (PillBoxException e) {
            errorDialog("Cannot confirm dose", e.getMessage());
        }
    }

    private void skipDose() {
        String medId = askMedId("Skip dose", "Medicine id to skip (e.g. M001):");
        if (medId == null) return;
        try {
            String result = app.getController().skipDose(patient, medId);
            infoDialog("Dose skipped", result);
        } catch (PillBoxException e) {
            errorDialog("Cannot skip dose", e.getMessage());
        }
    }

    private void emergency() {
        try {
            String result = app.getController().pressEmergency(patient);
            JOptionPane.showMessageDialog(this, result, "Emergency alert sent",
                    JOptionPane.WARNING_MESSAGE);
        } catch (PillBoxException e) {
            errorDialog("Emergency failed", e.getMessage());
        }
    }

    private void askHabitTips() {
        final Patient p = patient;
        JOptionPane.showMessageDialog(this,
                "Asking the AI coach...\nThe result will appear on the next page.",
                "Habit tips", JOptionPane.INFORMATION_MESSAGE);
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                return app.getController().getHabitTipsText(p);
            }
            @Override
            protected void done() {
                try {
                    app.showResult("AI habit tips", get(), GuiMain.PATIENT);
                } catch (Exception ex) {
                    errorDialog("AI coach", "Could not get habit tips.");
                }
            }
        }.execute();
    }

    private void changeAlarmMode() {
        // Small modal dialog with the three valid modes (same options as the console).
        JDialog dialog = new JDialog();
        dialog.setTitle("Change alarm mode");
        dialog.setModal(true);
        dialog.setLayout(new BorderLayout());
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(GuiTheme.CARD);
        panel.setBorder(BorderFactory.createEmptyBorder(16, 20, 12, 20));

        JLabel question = new JLabel("How should the pill box alert you?");
        question.setFont(GuiTheme.HEADER_FONT);
        question.setAlignmentX(CENTER_ALIGNMENT);
        panel.add(question);
        panel.add(Box.createVerticalStrut(10));

        JPanel radios = new JPanel();
        radios.setOpaque(false);
        JRadioButton loud = new JRadioButton("LOUD");
        JRadioButton vibrate = new JRadioButton("VIBRATE");
        JRadioButton both = new JRadioButton("BOTH");
        for (JRadioButton rb : new JRadioButton[]{loud, vibrate, both}) {
            rb.setFont(GuiTheme.BODY_FONT);
            rb.setOpaque(false);
        }
        String current = patient.getAlarmMode();
        if ("VIBRATE".equals(current)) vibrate.setSelected(true);
        else if ("BOTH".equals(current)) both.setSelected(true);
        else loud.setSelected(true);
        ButtonGroup group = new ButtonGroup();
        group.add(loud);
        group.add(vibrate);
        group.add(both);
        radios.add(loud);
        radios.add(vibrate);
        radios.add(both);
        radios.setAlignmentX(CENTER_ALIGNMENT);
        panel.add(radios);

        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        JButton save = GuiTheme.primaryButton("Save");
        save.addActionListener(ev -> {
            String chosen = loud.isSelected() ? "LOUD" : vibrate.isSelected() ? "VIBRATE" : "BOTH";
            patient.setAlarmMode(chosen);
            dialog.dispose();
            infoDialog("Alarm mode", "Alarm mode set to " + chosen + ".");
        });
        JButton cancel = GuiTheme.secondaryButton("Cancel");
        cancel.addActionListener(ev -> dialog.dispose());
        buttons.add(cancel);
        buttons.add(save);
        panel.add(buttons);

        dialog.add(panel, BorderLayout.CENTER);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    // ---------- small helpers ----------

    /** Input dialog for a medicine id; null when cancelled or left empty. */
    private String askMedId(String title, String message) {
        String s = JOptionPane.showInputDialog(this, message, title, JOptionPane.QUESTION_MESSAGE);
        if (s == null) return null;
        s = s.trim();
        if (s.isEmpty()) {
            errorDialog(title, "Please enter a medicine id.");
            return null;
        }
        return s;
    }

    private void infoDialog(String title, String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.INFORMATION_MESSAGE);
    }

    private void errorDialog(String title, String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.ERROR_MESSAGE);
    }
}
