import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionListener;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;

/**
 * Weekly reports & AI screen (GUI phase, Member 4).
 *
 * Used by a logged-in caregiver. Both the weekly report and the AI summary
 * can take seconds (the report writes a file; the AI does a network call
 * that may block up to ~28 seconds), so BOTH run on a SwingWorker - the
 * interface stays responsive and updates happen back on the event thread.
 *
 * Controller methods used (existing, unmodified):
 *   getWeeklyReportText(Caregiver, String patientId) - throws InvalidInputException
 *   getAISummaryText(Caregiver, String patientId)    - throws InvalidInputException
 */
public class GuiReportsPanel extends JPanel {

    private final GuiMain app;
    private Caregiver caregiver;

    private final JLabel headerLabel = new JLabel();
    /** Dropdown of this caregiver's linked patients ("P001 - Ali"); parallel
     *  array holds the real ids passed to the controller. */
    private final JComboBox<String> patientBox = new JComboBox<>();
    private String[] patientIds = new String[0];
    private final JTextArea contentArea = new JTextArea(14, 36);
    private final JLabel statusLabel = new JLabel(" ", JLabel.CENTER);
    private final JButton reportButton = GuiTheme.primaryButton("Generate weekly report");
    private final JButton aiButton = GuiTheme.primaryButton("AI weekly summary");

    public GuiReportsPanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        headerLabel.setFont(GuiTheme.TITLE_FONT);
        headerLabel.setForeground(GuiTheme.TEXT_DARK);
        headerLabel.setAlignmentX(CENTER_ALIGNMENT);
        add(Box.createVerticalStrut(14));
        add(headerLabel);
        add(Box.createVerticalStrut(4));
        JLabel sub = GuiTheme.hint("Weekly adherence report and AI-generated summary");
        sub.setAlignmentX(CENTER_ALIGNMENT);
        add(sub);
        add(Box.createVerticalStrut(12));

        // ---- patient selector card ----
        JPanel selectorCard = GuiTheme.card(470, 90);
        selectorCard.setLayout(new BoxLayout(selectorCard, BoxLayout.Y_AXIS));
        patientBox.setFont(GuiTheme.BODY_FONT);
        patientBox.setBackground(GuiTheme.CARD);
        patientBox.setForeground(GuiTheme.TEXT_DARK);
        JPanel selectorRow = new JPanel();
        selectorRow.setOpaque(false);
        selectorRow.add(GuiTheme.label("Patient:"));
        selectorRow.add(Box.createHorizontalStrut(8));
        selectorRow.add(patientBox);
        selectorCard.add(selectorRow);

        statusLabel.setFont(GuiTheme.SMALL_FONT);
        statusLabel.setForeground(GuiTheme.PRIMARY_DARK);
        statusLabel.setAlignmentX(CENTER_ALIGNMENT);
        selectorCard.add(Box.createVerticalStrut(4));
        selectorCard.add(statusLabel);
        add(selectorCard);

        add(Box.createVerticalStrut(10));

        // ---- result card ----
        JPanel card = GuiTheme.card(470, 280);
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

        // ---- buttons ----
        JPanel row = new JPanel();
        row.setOpaque(false);
        reportButton.addActionListener(e -> runInBackground("report"));
        aiButton.addActionListener(e -> runInBackground("ai"));
        row.add(reportButton);
        row.add(Box.createHorizontalStrut(12));
        row.add(aiButton);
        JButton back = GuiTheme.secondaryButton("Back");
        back.addActionListener(e -> goBack());
        row.add(back);
        add(row);

        add(Box.createVerticalGlue());
    }

    /**
     * Returns to the caregiver dashboard if one is logged in; otherwise to
     * the welcome menu (covers direct entry without a login session).
     */
    private void goBack() {
        if (caregiver != null) {
            app.showScreen(GuiMain.CAREGIVER);
        } else {
            app.showScreen(GuiMain.WELCOME);
        }
    }

    /** Called by the caregiver screen when it opens the reports view.
     *  Rebuilds the patient dropdown from the backend, so newly registered
     *  patients appear without restarting. */
    public void openFor(Caregiver c) {
        this.caregiver = c;
        headerLabel.setText("Reports & AI - caregiver: " + c.getName());
        contentArea.setText("");
        statusLabel.setText(" ");

        patientBox.removeAllItems();
        patientIds = new String[c.getPatientCount()];
        for (int i = 0; i < c.getPatientCount(); i++) {
            String pid = c.getPatientId(i);
            Patient p = app.getController().findPatient(pid);
            String pname = (p == null) ? pid : p.getName();
            patientIds[i] = pid;
            patientBox.addItem(pid + " - " + pname);
        }
        if (patientBox.getItemCount() == 0) {
            patientBox.addItem("(no patients registered)");
        }
    }

    /**
     * Runs the chosen operation on a background worker. The controller calls
     * stay exactly the same as in the console version; only the thread differs.
     */
    private void runInBackground(final String operation) {
        if (caregiver == null) {
            JOptionPane.showMessageDialog(this, "Please log in as a caregiver first.",
                    "Not logged in", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (caregiver.getPatientCount() == 0) {
            JOptionPane.showMessageDialog(this,
                    "You have no registered patients yet.\nRegister a patient first.",
                    "No patients", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int selected = patientBox.getSelectedIndex();
        if (selected < 0 || selected >= patientIds.length) {
            JOptionPane.showMessageDialog(this, "Please select a patient.",
                    "Patient required", JOptionPane.WARNING_MESSAGE);
            return;
        }
        // Real patient id from the dropdown, not typed text.
        final String patientId = patientIds[selected];

        // Fast pre-check on the event thread so invalid ids never spawn a worker.
        if (app.getController().findPatient(patientId) == null
                || !caregiver.looksAfter(patientId)) {
            JOptionPane.showMessageDialog(this,
                    "Patient not found or not linked to you.",
                    "Invalid patient", JOptionPane.ERROR_MESSAGE);
            return;
        }

        setBusy(true);
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                try {
                    if ("report".equals(operation)) {
                        return app.getController().getWeeklyReportText(caregiver, patientId);
                    }
                    return app.getController().getAISummaryText(caregiver, patientId);
                } catch (PillBoxException e) {
                    return "ERROR: " + e.getMessage();
                }
            }
            @Override
            protected void done() {
                setBusy(false);
                try {
                    String result = get();
                    if (result != null && result.startsWith("ERROR: ")) {
                        statusLabel.setText("Failed");
                        JOptionPane.showMessageDialog(GuiReportsPanel.this,
                                result.substring(7), "Request failed", JOptionPane.ERROR_MESSAGE);
                    } else {
                        statusLabel.setText("Done");
                        contentArea.setText(result);
                        contentArea.setCaretPosition(0);
                    }
                } catch (Exception ex) {
                    statusLabel.setText("Failed");
                    JOptionPane.showMessageDialog(GuiReportsPanel.this,
                            "The operation could not be completed.", "Request failed",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void setBusy(boolean busy) {
        reportButton.setEnabled(!busy);
        aiButton.setEnabled(!busy);
        patientBox.setEnabled(!busy);
        statusLabel.setText(busy ? "Working... (AI/report requests can take a few seconds)" : " ");
    }
}
