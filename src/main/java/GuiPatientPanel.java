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
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

/**
 * Patient dashboard (GUI phase, Member 2).
 *
 * Shows after login when the User is a Patient. All features call existing
 * controller methods; nothing is re-implemented:
 *   getScheduleText, confirmDose, skipDose, getHistoryText, pressEmergency,
 *   getHabitTipsText (via SwingWorker - the AI call can block for seconds).
 * Alarm mode uses Patient.getAlarmMode()/setAlarmMode() (setAlarmMode safely
 * ignores values that are not LOUD/VIBRATE/BOTH; the dialog only offers those).
 */
public class GuiPatientPanel extends JPanel {

    private final GuiMain app;
    private Patient patient;

    private final JLabel headerLabel = new JLabel();
    private final JTextArea contentArea = new JTextArea(14, 36);

    public GuiPatientPanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        headerLabel.setFont(GuiTheme.TITLE_FONT);
        headerLabel.setForeground(GuiTheme.TEXT_DARK);
        headerLabel.setAlignmentX(CENTER_ALIGNMENT);
        add(Box.createVerticalStrut(14));
        add(headerLabel);
        add(Box.createVerticalStrut(4));
        JLabel sub = GuiTheme.hint("Your pill box - schedule, doses and reminders");
        sub.setAlignmentX(CENTER_ALIGNMENT);
        add(sub);
        add(Box.createVerticalStrut(12));

        // ---- content card: schedule / history / AI tips shown here ----
        JPanel card = GuiTheme.card(470, 330);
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

        // ---- action buttons (wrap via GridLayout so narrow windows re-flow) ----
        JPanel rows = new JPanel(new java.awt.GridLayout(0, 2, 10, 10));
        rows.setOpaque(false);
        rows.add(action("View today's schedule", e -> showSchedule()));
        rows.add(action("Check dose history", e -> showHistory()));
        rows.add(action("Confirm dose taken", e -> confirmDose()));
        rows.add(action("Skip dose", e -> skipDose()));
        rows.add(action("Habit tips (AI)", e -> askHabitTips()));
        rows.add(action("Emergency", e -> emergency()));
        rows.add(action("Alarm mode", e -> changeAlarmMode()));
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

    /** Called by the login screen right after a successful patient login. */
    public void openFor(Patient p) {
        this.patient = p;
        headerLabel.setText("Patient: " + p.getName() + " (" + p.getId() + ")");
        showSchedule();
    }

    // ---------- feature actions (all delegate to the controller) ----------

    private void showSchedule() {
        contentArea.setText(app.getController().getScheduleText(patient));
        contentArea.setCaretPosition(0);
    }

    private void showHistory() {
        contentArea.setText(app.getController().getHistoryText(patient));
        contentArea.setCaretPosition(0);
    }

    private void confirmDose() {
        String medId = askMedId("Confirm dose", "Medicine id to confirm (e.g. M001):");
        if (medId == null) return;
        try {
            String result = app.getController().confirmDose(patient, medId);
            infoDialog("Dose confirmed", result);
            app.refreshClock();
            showSchedule();   // stock count changed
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
            showHistory();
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
        setBusy(true, "Asking the AI coach...");
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                return app.getController().getHabitTipsText(p);
            }
            @Override
            protected void done() {
                setBusy(false, null);
                try {
                    contentArea.setText(get());
                    contentArea.setCaretPosition(0);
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

    /** Disables nothing visual yet (AI worker runs in background); placeholder for busy state. */
    private void setBusy(boolean busy, String message) {
        if (busy && message != null) {
            contentArea.setText(message + "\n(This can take a few seconds - please wait.)");
        }
    }
}
