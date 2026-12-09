import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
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
    private boolean updatingDropdown = false;
    private final JTextArea contentArea = new JTextArea(14, 36);
    private final JLabel statusLabel = new JLabel(" ", JLabel.CENTER);
    private final JButton reportButton = GuiTheme.macaronButton("Generate Weekly Report", GuiTheme.ButtonTone.PASTEL_BLUE);
    private final JButton aiButton = GuiTheme.macaronButton("AI Weekly Summary", GuiTheme.ButtonTone.SOFT_TEAL);

    public GuiReportsPanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        add(Box.createVerticalStrut(6));
        add(GuiTheme.pageHeader(headerLabel,
                "Weekly adherence report and AI-generated caregiver summary",
                "<  Back", e -> goBack()));
        add(Box.createVerticalStrut(12));

        // ---- patient selector Bento card ----
        JPanel selectorCard = GuiTheme.card();
        selectorCard.setPreferredSize(new Dimension(660, 96));
        selectorCard.setMaximumSize(new Dimension(680, 110));
        selectorCard.setAlignmentX(CENTER_ALIGNMENT);
        selectorCard.setLayout(new BoxLayout(selectorCard, BoxLayout.Y_AXIS));
        patientBox.setFont(GuiTheme.BODY_FONT);
        patientBox.setBackground(GuiTheme.CARD);
        patientBox.setForeground(GuiTheme.TEXT_DARK);
        patientBox.addActionListener(e -> onPatientChanged());
        JPanel selectorRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        selectorRow.setOpaque(false);
        selectorRow.add(GuiTheme.label("Patient:"));
        selectorRow.add(patientBox);
        selectorCard.add(selectorRow);

        statusLabel.setFont(GuiTheme.SMALL_FONT);
        statusLabel.setForeground(GuiTheme.PRIMARY);
        statusLabel.setAlignmentX(CENTER_ALIGNMENT);
        selectorCard.add(Box.createVerticalStrut(6));
        selectorCard.add(statusLabel);
        add(selectorCard);

        add(Box.createVerticalStrut(12));

        // ---- result Bento card ----
        JPanel card = GuiTheme.card();
        card.setPreferredSize(new Dimension(660, 310));
        card.setMaximumSize(new Dimension(680, 340));
        card.setAlignmentX(CENTER_ALIGNMENT);
        card.setLayout(new BorderLayout());
        contentArea.setEditable(false);
        contentArea.setFont(GuiTheme.BODY_FONT);
        contentArea.setForeground(GuiTheme.TEXT_DARK);
        contentArea.setBackground(GuiTheme.BACKGROUND);
        contentArea.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        contentArea.setLineWrap(true);
        contentArea.setWrapStyleWord(true);
        JScrollPane scroll = new JScrollPane(contentArea);
        scroll.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        card.add(scroll, BorderLayout.CENTER);
        add(card);

        add(Box.createVerticalStrut(14));

        // ---- buttons ----
        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(680, 48));
        reportButton.setPreferredSize(new Dimension(210, 38));
        aiButton.setPreferredSize(new Dimension(190, 38));
        reportButton.addActionListener(e -> runInBackground("report"));
        aiButton.addActionListener(e -> runInBackground("ai"));
        JButton back = GuiTheme.pillButton(
                "<  Back", GuiTheme.CARD, GuiTheme.TEXT_DARK, GuiTheme.BORDER);
        back.addActionListener(e -> goBack());
        row.add(back);
        row.add(reportButton);
        row.add(aiButton);
        add(row);

        add(Box.createVerticalGlue());
    }

    private void goBack() {
        app.goBackOr(caregiver != null ? GuiMain.CAREGIVER : GuiMain.WELCOME);
    }

    /** Called by the caregiver screen when it opens the reports view.
     *  Rebuilds the patient dropdown from the backend, so newly registered
     *  patients appear without restarting. */
    public void openFor(Caregiver c) {
        openFor(c, null);
    }

    /** Opens Reports & AI pre-selected to the caregiver's active selected patient. */
    public void openFor(Caregiver c, String selectedPatientId) {
        this.caregiver = c;
        contentArea.setText("");
        statusLabel.setText(" ");

        updatingDropdown = true;
        try {
            patientBox.removeAllItems();
            Patient[] linked = app.getController().getLinkedPatients(c);
            patientIds = new String[linked.length];
            int matchIdx = 0;
            for (int i = 0; i < linked.length; i++) {
                patientIds[i] = linked[i].getId();
                patientBox.addItem(linked[i].getId() + " - " + linked[i].getName());
                if (linked[i].getId().equals(selectedPatientId)) {
                    matchIdx = i;
                }
            }
            if (patientBox.getItemCount() == 0) {
                patientBox.addItem("(no patients registered)");
                headerLabel.setText("Reports & AI - " + c.getName());
            } else {
                patientBox.setSelectedIndex(matchIdx);
                Patient active = linked[matchIdx];
                headerLabel.setText("Reports & AI - " + active.getName() + " (" + active.getId() + ")");
            }
        } finally {
            updatingDropdown = false;
        }
    }

    private void onPatientChanged() {
        if (updatingDropdown || caregiver == null) {
            return;
        }
        int idx = patientBox.getSelectedIndex();
        if (idx >= 0 && idx < patientIds.length) {
            Patient active = app.getController().getAuthorisedPatient(caregiver, patientIds[idx]);
            if (active != null) {
                headerLabel.setText("Reports & AI - " + active.getName() + " (" + active.getId() + ")");
            }
            contentArea.setText("");
            statusLabel.setText(" ");
        }
    }

    /**
     * Runs the chosen operation on a background worker. The controller calls
     * stay exactly the same as in the console version; only the thread differs.
     */
    private void runInBackground(final String operation) {
        if (caregiver == null) {
            GuiDialog.showWarning(this, "Not Logged In", "Please log in as a caregiver first.");
            return;
        }
        if (caregiver.getPatientCount() == 0) {
            GuiDialog.showWarning(this, "No Patients",
                    "You have no registered patients yet.\nRegister a patient first.");
            return;
        }
        int selected = patientBox.getSelectedIndex();
        if (selected < 0 || selected >= patientIds.length) {
            GuiDialog.showWarning(this, "Patient Required", "Please select a patient.");
            return;
        }
        final String patientId = patientIds[selected];

        if (app.getController().findPatient(patientId) == null
                || !caregiver.looksAfter(patientId)) {
            GuiDialog.showError(this, "Invalid Patient", "Patient not found or not linked to you.");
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
                        GuiDialog.showError(GuiReportsPanel.this, "Request Failed", result.substring(7));
                    } else {
                        statusLabel.setText("Done");
                        contentArea.setText(result);
                        contentArea.setCaretPosition(0);
                    }
                } catch (Exception ex) {
                    statusLabel.setText("Failed");
                    GuiDialog.showError(GuiReportsPanel.this, "Request Failed",
                            "The operation could not be completed.");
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
