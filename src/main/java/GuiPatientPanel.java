import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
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
    private final JLabel statusHeader = GuiTheme.header("Medication Status");
    private final JPanel statusListPanel = new JPanel();

    public GuiPatientPanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        statusListPanel.setLayout(new BoxLayout(statusListPanel, BoxLayout.Y_AXIS));
        statusListPanel.setBackground(GuiTheme.CARD);

        headerLabel.setFont(GuiTheme.TITLE_FONT);
        headerLabel.setForeground(GuiTheme.TEXT_DARK);
        headerLabel.setAlignmentX(CENTER_ALIGNMENT);
        add(Box.createVerticalStrut(14));
        add(headerLabel);
        add(Box.createVerticalStrut(16));

        // ---- Medication Status section (read-only; refreshes with the clock,
        //      confirmations, skips and missed-dose simulations) ----
        // Shown at the top of the dashboard: medicines for the current
        // simulated day with name, time, dosage and DUE/TAKEN/SKIPPED/MISSED
        // status; the actions sit below it.
        JPanel statusCard = GuiTheme.card(460, 240);
        statusCard.setLayout(new BorderLayout(0, 8));
        statusCard.add(statusHeader, BorderLayout.NORTH);
        JScrollPane statusScroll = new JScrollPane(statusListPanel);
        statusScroll.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        statusScroll.getVerticalScrollBar().setUnitIncrement(14);
        statusCard.add(statusScroll, BorderLayout.CENTER);
        statusCard.setMaximumSize(new Dimension(470, 260));
        add(statusCard);

        add(Box.createVerticalStrut(14));

        // ---- action menu (wrapping grid; results go to their own page) ----
        JPanel card = GuiTheme.card(460, 220);
        card.setLayout(new java.awt.GridLayout(0, 2, 10, 10));
        card.add(action("Check dose history", e -> showHistory()));
        card.add(action("Confirm dose taken", e -> confirmDose()));
        card.add(action("Skip dose", e -> skipDose()));
        card.add(action("Habit tips (AI)", e -> askHabitTips()));
        card.add(action("Emergency", e -> emergency()));
        card.add(action("Alarm mode", e -> changeAlarmMode()));
        card.add(action("Health image history", e -> openHealthHistory()));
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

    // ---------- Medication Status (read-only rendering of backend state) ----------

    /** Rebuilds the status list from the controller for the logged-in patient.
     *  Public so GuiMain can refresh it on clock changes / re-shows. */
    public void refreshStatus() {
        statusListPanel.removeAll();
        if (patient == null) {
            statusListPanel.add(GuiTheme.hint("Not logged in."));
            return;
        }
        Medication[] today = app.getController().getTodayMedications(patient);
        if (today.length == 0) {
            statusListPanel.add(GuiTheme.hint("No medicine scheduled for "
                    + app.getController().getCurrentDay() + "."));
        } else {
            for (Medication m : today) {
                statusListPanel.add(statusRow(m));
            }
        }
        statusHeader.setText("Medication Status - " + app.getController().getCurrentDay()
                + " " + app.getController().getCurrentTime());
        statusListPanel.revalidate();
        statusListPanel.repaint();
    }

    /** One read-only row: medicine name, dose time, dosage + status badge. */
    private JPanel statusRow(Medication m) {
        JPanel row = new JPanel();
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
        row.setBackground(GuiTheme.CARD);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, GuiTheme.BORDER),
                BorderFactory.createEmptyBorder(6, 10, 6, 6)));

        String info = m.getName() + "  -  " + m.getTime()
                + (m.getDose() == null || m.getDose().isEmpty() ? "" : "  -  " + m.getDose());
        JLabel infoLabel = new JLabel(info);
        infoLabel.setFont(GuiTheme.BODY_FONT);
        infoLabel.setForeground(GuiTheme.TEXT_DARK);
        row.add(infoLabel);
        row.add(Box.createHorizontalGlue());
        row.add(badge(app.getController().getDoseStatus(patient, m)));
        return row;
    }

    /** Coloured status badge - small, rounded, read-only. */
    private JLabel badge(String status) {
        Color bg;
        Color fg;
        String text;
        switch (status == null ? "" : status) {
            case "TAKEN":   bg = new Color(0xDC, 0xE8, 0xE1); fg = new Color(0x24, 0x3B, 0x35); text = "TAKEN";   break;
            case "SKIPPED": bg = new Color(0xE3, 0xE7, 0xE2); fg = new Color(0x74, 0x81, 0x7B); text = "SKIPPED"; break;
            case "MISSED":  bg = new Color(0xFA, 0xEF, 0xEB); fg = new Color(0xC7, 0x7D, 0x63); text = "MISSED";  break;
            default:        bg = new Color(0xF7, 0xF5, 0xF0); fg = new Color(0x8F, 0xA9, 0x9B); text = "DUE";     break;
        }
        JLabel b = new JLabel(" " + text + " ", JLabel.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        b.setOpaque(false);
        b.setBackground(bg);
        b.setForeground(fg);
        b.setFont(GuiTheme.SMALL_FONT);
        b.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
        return b;
    }

    private JButton action(String text, java.awt.event.ActionListener l) {
        return GuiTheme.menuButton(text, l);
    }

    /** Opens the health image history screen for this patient (view-only:
     *  uploads and AI analysis are caregiver operations). */
    private void openHealthHistory() {
        if (patient != null) {
            app.openHealthHistoryFor(patient);
        }
    }

    /** Called by the login screen right after a successful patient login. */
    public void openFor(Patient p) {
        this.patient = p;
        headerLabel.setText("Patient: " + p.getName() + " (" + p.getId() + ")");
        refreshStatus();
    }

    // ---------- feature actions (all delegate to the controller) ----------
    // (Today's schedule is shown permanently by the Medication Status card
    //  above; there is no separate schedule screen any more.)

    private void showHistory() {
        app.showResult("Dose history",
                app.getController().getHistoryText(patient), GuiMain.PATIENT);
    }

    private void confirmDose() {
        // Medicines currently due for THIS logged-in patient, from the backend.
        Medication[] due = app.getController().getDueMedications(patient);
        if (due == null || due.length == 0) {
            infoDialog("Confirm dose",
                    "No medicine is due right now.\n(Doses are due for 30 minutes"
                    + " from their scheduled time.)");
            return;
        }

        // Selectable checklist: user-friendly label per medicine (name, dose
        // time, dosage) - no internal ids as the main label. The id is kept
        // in a parallel array and passed to the backend on confirmation.
        JCheckBox[] boxes = new JCheckBox[due.length];
        String[] medIds = new String[due.length];
        buildDueList(due, boxes, medIds);

        JPanel form = new JPanel(new java.awt.BorderLayout(0, 8));
        form.setBackground(GuiTheme.CARD);
        form.add(GuiTheme.label("Select the medicine(s) you have taken:"), java.awt.BorderLayout.NORTH);
        form.add(dueListScrollPane(boxes), java.awt.BorderLayout.CENTER);

        int ok = JOptionPane.showConfirmDialog(this, form,
                "Confirm dose taken", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;

        // Collect the selected medicines and confirm each one through the
        // existing controller method (which re-validates day, duplicates,
        // window and stock, and persists the log).
        StringBuilder success = new StringBuilder();
        StringBuilder errors = new StringBuilder();
        int confirmed = 0;
        for (int i = 0; i < boxes.length; i++) {
            if (!boxes[i].isSelected()) continue;
            try {
                String result = app.getController().confirmDose(patient, medIds[i]);
                confirmed++;
                success.append(result).append("\n");
            } catch (PillBoxException e) {
                // e.g. already recorded or no longer inside the window.
                errors.append(medIds[i]).append(": ").append(e.getMessage()).append("\n");
            }
        }
        if (confirmed == 0 && errors.length() > 0) {
            errorDialog("Confirm dose", errors.toString().trim());
        } else {
            String message = success.toString().trim();
            if (errors.length() > 0) {
                message += "\n\nCould not confirm:\n" + errors.toString().trim();
            }
            infoDialog("Dose confirmed", message);
            app.refreshClock();
            refreshStatus();
        }
    }

    private void skipDose() {
        // Same checklist interface as Confirm Dose: only medicines currently
        // due, shown as name/time/dosage - no ids typed by the patient.
        Medication[] due = app.getController().getDueMedications(patient);
        if (due == null || due.length == 0) {
            infoDialog("Skip dose",
                    "No medicine is due right now.\n(Doses are due for 30 minutes"
                    + " from their scheduled time.)");
            return;
        }
        JCheckBox[] boxes = new JCheckBox[due.length];
        String[] medIds = new String[due.length];
        buildDueList(due, boxes, medIds);

        JPanel form = new JPanel(new java.awt.BorderLayout(0, 8));
        form.setBackground(GuiTheme.CARD);
        form.add(GuiTheme.label("Select the medicine(s) you deliberately skip:"), java.awt.BorderLayout.NORTH);
        form.add(dueListScrollPane(boxes), java.awt.BorderLayout.CENTER);

        int ok = JOptionPane.showConfirmDialog(this, form,
                "Skip dose", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;

        // Confirmation before skipping (as required).
        int confirm = JOptionPane.showConfirmDialog(this,
                "Skip the selected dose(s)?\nNo pill will be removed from stock.",
                "Confirm skip", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) return;

        StringBuilder success = new StringBuilder();
        StringBuilder errors = new StringBuilder();
        int skipped = 0;
        for (int i = 0; i < boxes.length; i++) {
            if (!boxes[i].isSelected()) continue;
            try {
                String result = app.getController().skipDose(patient, medIds[i]);
                skipped++;
                success.append(result).append("\n");
            } catch (PillBoxException e) {
                // e.g. already recorded or no longer inside the window.
                errors.append(boxes[i].getText()).append(": ").append(e.getMessage()).append("\n");
            }
        }
        if (skipped == 0 && errors.length() > 0) {
            errorDialog("Skip dose", errors.toString().trim());
        } else {
            String message = success.toString().trim();
            if (errors.length() > 0) {
                message += "\n\nCould not skip:\n" + errors.toString().trim();
            }
            infoDialog("Dose skipped", message);
            refreshStatus();
        }
    }

    // ---------- shared checklist helpers (used by confirmDose and skipDose) ----------

    /** Fills the checkboxes and id array for the given due medicines. */
    private void buildDueList(Medication[] due, JCheckBox[] boxes, String[] medIds) {
        for (int i = 0; i < due.length; i++) {
            Medication m = due[i];
            medIds[i] = m.getId();
            String label = m.getName() + "   -   " + m.getTime()
                    + (m.getDose() == null || m.getDose().isEmpty() ? "" : "   -   " + m.getDose());
            boxes[i] = new JCheckBox(label);
            boxes[i].setFont(GuiTheme.BODY_FONT);
            boxes[i].setBackground(GuiTheme.CARD);
            boxes[i].setForeground(GuiTheme.TEXT_DARK);
            boxes[i].setFocusPainted(false);
        }
    }

    /** Scrollable checklist panel shared by both dialogs. */
    private JScrollPane dueListScrollPane(JCheckBox[] boxes) {
        JPanel list = new JPanel();
        list.setLayout(new javax.swing.BoxLayout(list, javax.swing.BoxLayout.Y_AXIS));
        list.setBackground(GuiTheme.CARD);
        for (JCheckBox box : boxes) {
            list.add(box);
        }
        JScrollPane listScroll = new JScrollPane(list);
        listScroll.setPreferredSize(new Dimension(340, Math.min(150, boxes.length * 34 + 12)));
        listScroll.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        return listScroll;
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

    private void infoDialog(String title, String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.INFORMATION_MESSAGE);
    }

    private void errorDialog(String title, String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.ERROR_MESSAGE);
    }
}
