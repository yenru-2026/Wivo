import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/**
 * Caregiver dashboard styled in the Soft Minimalist Bento UI ("Clinical Calm")
 * with the coordinated 9-tone Macaron button palette and strict selected-patient
 * filtering.
 *
 * Patient selection behaviour:
 *  - 0 linked patients: displays "No patients are currently linked to your caregiver account."
 *  - 1 linked patient: automatically selects that patient and shows their data.
 *  - 2+ linked patients: displays "-- Select a linked patient --" initially so no
 *    patient data is shown until chosen; switching patients immediately updates all
 *    dashboard cards and propagates to every caregiver screen.
 *
 * All data queries go through PillBoxController's ownership-validated methods
 * using plain arrays only (zero Java Collections).
 */
public class GuiCaregiverPanel extends JPanel {

    private static final int CONTENT_MAX_W = 680;
    private static final String SELECT_PLACEHOLDER = "-- Select a linked patient --";
    private static final String NO_LINKED_MESSAGE =
            "No patients are currently linked to your caregiver account.";

    private final GuiMain app;
    private Caregiver caregiver;

    /** Parallel array matching patientSelectorBox items (index 0 may be null when placeholder shown). */
    private String[] selectorPatientIds = new String[0];
    private boolean updatingSelector = false;

    private final JLabel greetingLabel = new JLabel("Caregiver Dashboard");
    private final JComboBox<String> patientSelectorBox = new JComboBox<>();
    private final JLabel selectedPatientBadge = GuiTheme.pillBadge(
            "No patient selected", GuiTheme.PRIMARY_LIGHT, GuiTheme.TEXT_MUTED);
    private final JLabel selectionStatusLabel = GuiTheme.hint(" ");

    // ---- Selected-patient filtered metrics ----
    private final JLabel medsMetricValue = new JLabel("-");
    private final JLabel medsMetricSub = GuiTheme.hint("Select a patient");
    private final JLabel adherenceMetricValue = new JLabel("-");
    private final JLabel adherenceMetricSub = GuiTheme.hint("Select a patient");
    private final JLabel alertsMetricValue = new JLabel("-");
    private final JLabel alertsMetricSub = GuiTheme.hint("Select a patient");

    // ---- Selected-patient live preview panels ----
    private final JLabel medListHeading = GuiTheme.header("Selected Patient Medications & Stock");
    private final JPanel medPreviewPanel = new JPanel();
    private final JLabel activityHeading = GuiTheme.header("Recent Dose History & Alerts");
    private final JPanel activityPreviewPanel = new JPanel();

    public GuiCaregiverPanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        add(Box.createVerticalStrut(6));
        add(buildHeaderRow());
        add(Box.createVerticalStrut(12));
        add(buildPatientSelectorCard());
        add(Box.createVerticalStrut(12));
        add(buildMetricsRow());
        add(Box.createVerticalStrut(12));
        add(buildMedicationsPreviewCard());
        add(Box.createVerticalStrut(12));
        add(buildActivityPreviewCard());
        add(Box.createVerticalStrut(12));
        add(buildActionCards());
        add(Box.createVerticalStrut(14));
        add(Box.createVerticalGlue());
    }

    // ==================== BENTO CARD BUILDERS ====================

    private JPanel buildHeaderRow() {
        JPanel topBox = new JPanel(new BorderLayout(10, 0));
        topBox.setOpaque(false);
        topBox.setMaximumSize(new Dimension(CONTENT_MAX_W, 56));
        topBox.setAlignmentX(CENTER_ALIGNMENT);

        JPanel greetCol = new JPanel();
        greetCol.setOpaque(false);
        greetCol.setLayout(new BoxLayout(greetCol, BoxLayout.Y_AXIS));
        greetingLabel.setFont(GuiTheme.TITLE_FONT);
        greetingLabel.setForeground(GuiTheme.TEXT_DARK);
        greetingLabel.setAlignmentX(LEFT_ALIGNMENT);
        JLabel sub = GuiTheme.hint("Select a linked patient to monitor medications, doses, alerts, and reports");
        sub.setAlignmentX(LEFT_ALIGNMENT);
        greetCol.add(greetingLabel);
        greetCol.add(Box.createVerticalStrut(2));
        greetCol.add(sub);
        topBox.add(greetCol, BorderLayout.CENTER);

        JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 8));
        rightActions.setOpaque(false);
        JButton logout = GuiTheme.macaronButton("Logout", GuiTheme.ButtonTone.NEUTRAL);
        logout.setPreferredSize(new Dimension(100, 36));
        logout.addActionListener(e -> app.logout());
        rightActions.add(logout);
        topBox.add(rightActions, BorderLayout.EAST);
        return topBox;
    }

    private JPanel buildPatientSelectorCard() {
        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(0, 10));
        card.setMaximumSize(new Dimension(CONTENT_MAX_W, 118));
        card.setAlignmentX(CENTER_ALIGNMENT);

        JPanel topRow = new JPanel(new BorderLayout(10, 0));
        topRow.setOpaque(false);

        JPanel leftSel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftSel.setOpaque(false);
        JLabel selectLbl = new JLabel("Select Patient:");
        selectLbl.setFont(new Font(GuiTheme.HEADER_FONT.getName(), Font.BOLD, 14));
        selectLbl.setForeground(GuiTheme.TEXT_DARK);
        patientSelectorBox.setFont(GuiTheme.BODY_FONT);
        patientSelectorBox.setBackground(GuiTheme.CARD);
        patientSelectorBox.setForeground(GuiTheme.TEXT_DARK);
        patientSelectorBox.setPreferredSize(new Dimension(250, 34));
        patientSelectorBox.addActionListener(e -> onPatientSelectionChanged());
        leftSel.add(selectLbl);
        leftSel.add(patientSelectorBox);

        JPanel rightBadge = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
        rightBadge.setOpaque(false);
        rightBadge.add(selectedPatientBadge);

        topRow.add(leftSel, BorderLayout.WEST);
        topRow.add(rightBadge, BorderLayout.EAST);
        card.add(topRow, BorderLayout.NORTH);

        selectionStatusLabel.setAlignmentX(LEFT_ALIGNMENT);
        card.add(selectionStatusLabel, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildMetricsRow() {
        JPanel row = new JPanel(new GridLayout(1, 3, 12, 0));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(CONTENT_MAX_W, 108));
        row.setAlignmentX(CENTER_ALIGNMENT);
        row.add(buildMetricCard("MEDICATIONS", medsMetricValue, medsMetricSub, GuiTheme.PRIMARY));
        row.add(buildMetricCard("ADHERENCE", adherenceMetricValue, adherenceMetricSub, GuiTheme.SUCCESS));
        row.add(buildMetricCard("PATIENT ALERTS", alertsMetricValue, alertsMetricSub, GuiTheme.WARNING));
        return row;
    }

    private static JPanel buildMetricCard(String eyebrowText, JLabel valueLabel,
                                          JLabel subLabel, Color accent) {
        JPanel card = GuiTheme.card();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        JLabel eyebrow = new JLabel(eyebrowText);
        eyebrow.setFont(new Font(GuiTheme.SMALL_FONT.getName(), Font.BOLD, 10));
        eyebrow.setForeground(GuiTheme.TEXT_MUTED);
        eyebrow.setAlignmentX(LEFT_ALIGNMENT);
        valueLabel.setFont(new Font(GuiTheme.TITLE_FONT.getName(), Font.BOLD, 24));
        valueLabel.setForeground(accent);
        valueLabel.setAlignmentX(LEFT_ALIGNMENT);
        subLabel.setAlignmentX(LEFT_ALIGNMENT);
        card.add(eyebrow);
        card.add(Box.createVerticalStrut(3));
        card.add(valueLabel);
        card.add(Box.createVerticalStrut(2));
        card.add(subLabel);
        return card;
    }

    private JPanel buildMedicationsPreviewCard() {
        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(0, 10));
        card.setMaximumSize(new Dimension(CONTENT_MAX_W, Integer.MAX_VALUE));
        card.setAlignmentX(CENTER_ALIGNMENT);
        card.add(medListHeading, BorderLayout.NORTH);

        medPreviewPanel.setOpaque(false);
        medPreviewPanel.setLayout(new BoxLayout(medPreviewPanel, BoxLayout.Y_AXIS));
        card.add(medPreviewPanel, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildActivityPreviewCard() {
        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(0, 10));
        card.setMaximumSize(new Dimension(CONTENT_MAX_W, Integer.MAX_VALUE));
        card.setAlignmentX(CENTER_ALIGNMENT);
        card.add(activityHeading, BorderLayout.NORTH);

        activityPreviewPanel.setOpaque(false);
        activityPreviewPanel.setLayout(new BoxLayout(activityPreviewPanel, BoxLayout.Y_AXIS));
        card.add(activityPreviewPanel, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildActionCards() {
        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        stack.setAlignmentX(CENTER_ALIGNMENT);

        // Card 1: Patient & Medication Management
        JPanel medCard = GuiTheme.card();
        medCard.setLayout(new BorderLayout(0, 12));
        medCard.setMaximumSize(new Dimension(CONTENT_MAX_W, 126));
        medCard.setAlignmentX(CENTER_ALIGNMENT);
        medCard.add(GuiTheme.header("Patient & Medication Management"), BorderLayout.NORTH);
        JPanel medGrid = new JPanel(new GridLayout(1, 3, 10, 0));
        medGrid.setOpaque(false);
        medGrid.add(bentoAction("Register Patient", GuiTheme.ButtonTone.SAGE_GREEN, e -> registerPatientDialog()));
        medGrid.add(bentoAction("Add Medicine", GuiTheme.ButtonTone.MINT_GREEN, e -> addMedicineDialog()));
        medGrid.add(bentoAction("Medicine Stock", GuiTheme.ButtonTone.PISTACHIO, e -> openStock()));
        medCard.add(medGrid, BorderLayout.CENTER);
        stack.add(medCard);
        stack.add(Box.createVerticalStrut(12));

        // Card 2: Monitoring, Alerts & Reports
        JPanel monCard = GuiTheme.card();
        monCard.setLayout(new BorderLayout(0, 12));
        monCard.setMaximumSize(new Dimension(CONTENT_MAX_W, 126));
        monCard.setAlignmentX(CENTER_ALIGNMENT);
        monCard.add(GuiTheme.header("Monitoring, Alerts & Reports"), BorderLayout.NORTH);
        JPanel monGrid = new JPanel(new GridLayout(1, 3, 10, 0));
        monGrid.setOpaque(false);
        monGrid.add(bentoAction("Dose Log", GuiTheme.ButtonTone.PASTEL_BLUE, e -> openLogs()));
        monGrid.add(bentoAction("Alerts", GuiTheme.ButtonTone.SOFT_PEACH, e -> openAlerts()));
        monGrid.add(bentoAction("Weekly Report & AI", GuiTheme.ButtonTone.LIGHT_LAVENDER, e -> openReports()));
        monCard.add(monGrid, BorderLayout.CENTER);
        stack.add(monCard);
        stack.add(Box.createVerticalStrut(12));

        // Card 3: Visual Health & Wellness
        JPanel healthCard = GuiTheme.card();
        healthCard.setLayout(new BorderLayout(0, 12));
        healthCard.setMaximumSize(new Dimension(CONTENT_MAX_W, 126));
        healthCard.setAlignmentX(CENTER_ALIGNMENT);
        healthCard.add(GuiTheme.header("Visual Health & Wellness"), BorderLayout.NORTH);
        JPanel healthGrid = new JPanel(new GridLayout(1, 3, 10, 0));
        healthGrid.setOpaque(false);
        healthGrid.add(bentoAction("Health Images", GuiTheme.ButtonTone.SOFT_TEAL, e -> openHealthImages()));
        healthGrid.add(bentoAction("Health Image History", GuiTheme.ButtonTone.PALE_YELLOW, e -> openHealthHistory()));
        healthGrid.add(bentoAction("TCM Wellness History", GuiTheme.ButtonTone.LIGHT_SAGE, e -> openTCMHistory()));
        healthCard.add(healthGrid, BorderLayout.CENTER);
        stack.add(healthCard);
        return stack;
    }

    private JButton bentoAction(String text, GuiTheme.ButtonTone tone, java.awt.event.ActionListener l) {
        JButton b = GuiTheme.macaronButton(text, tone);
        b.setPreferredSize(new Dimension(180, 40));
        b.addActionListener(l);
        return b;
    }

    // ==================== PATIENT SELECTION & DYNAMIC REFRESH ====================

    /** Called by GuiMain after caregiver login. Populates linked patients per Part 2.4 rules. */
    public void openFor(Caregiver c) {
        this.caregiver = c;
        greetingLabel.setText("Caregiver: " + c.getName() + " (" + c.getId() + ")");
        rebuildPatientSelector(null);
    }

    /** Refreshes the currently selected patient's dashboard cards whenever returning to Caregiver Dashboard. */
    public void refreshSummary() {
        if (caregiver == null) {
            return;
        }
        String keepId = app.getSelectedCaregiverPatientId();
        rebuildPatientSelector(keepId);
    }

    /**
     * Rebuilds the patient dropdown strictly from controller.getLinkedPatients(caregiver):
     * - 0 linked: disabled dropdown + clear message
     * - 1 linked: auto-selected immediately
     * - 2+ linked: placeholder first unless keepPatientId is already validly selected
     */
    private void rebuildPatientSelector(String keepPatientId) {
        updatingSelector = true;
        try {
            patientSelectorBox.removeAllItems();
            Patient[] linked = app.getController().getLinkedPatients(caregiver);

            if (linked.length == 0) {
                selectorPatientIds = new String[0];
                patientSelectorBox.addItem("No linked patients");
                patientSelectorBox.setEnabled(false);
                app.setSelectedCaregiverPatientId(null);
            } else if (linked.length == 1) {
                selectorPatientIds = new String[]{linked[0].getId()};
                patientSelectorBox.addItem(linked[0].getId() + " - " + linked[0].getName());
                patientSelectorBox.setEnabled(true);
                patientSelectorBox.setSelectedIndex(0);
                app.setSelectedCaregiverPatientId(linked[0].getId());
            } else {
                selectorPatientIds = new String[linked.length + 1];
                selectorPatientIds[0] = null;
                patientSelectorBox.addItem(SELECT_PLACEHOLDER);
                int selectIdx = 0;
                for (int i = 0; i < linked.length; i++) {
                    String pid = linked[i].getId();
                    selectorPatientIds[i + 1] = pid;
                    patientSelectorBox.addItem(pid + " - " + linked[i].getName());
                    if (pid.equals(keepPatientId)) {
                        selectIdx = i + 1;
                    }
                }
                patientSelectorBox.setEnabled(true);
                patientSelectorBox.setSelectedIndex(selectIdx);
                app.setSelectedCaregiverPatientId(selectorPatientIds[selectIdx]);
            }
        } finally {
            updatingSelector = false;
        }
        refreshSelectedPatientViews();
    }

    private void onPatientSelectionChanged() {
        if (updatingSelector || caregiver == null) {
            return;
        }
        int idx = patientSelectorBox.getSelectedIndex();
        String chosenId = (idx >= 0 && idx < selectorPatientIds.length)
                ? selectorPatientIds[idx] : null;
        // Validate ownership through controller before accepting context
        Patient authorised = app.getController().getAuthorisedPatient(caregiver, chosenId);
        app.setSelectedCaregiverPatientId(authorised == null ? null : authorised.getId());
        refreshSelectedPatientViews();
    }

    /** Programmatically selects a linked patient (used by tests or after registering a patient). */
    public boolean selectPatientById(String patientId) {
        if (caregiver == null) {
            return false;
        }
        Patient authorised = app.getController().getAuthorisedPatient(caregiver, patientId);
        if (authorised == null) {
            return false;
        }
        for (int i = 0; i < selectorPatientIds.length; i++) {
            if (authorised.getId().equals(selectorPatientIds[i])) {
                patientSelectorBox.setSelectedIndex(i);
                return true;
            }
        }
        return false;
    }

    public String getSelectedPatientId() {
        return app.getSelectedCaregiverPatientId();
    }

    /** Updates all metrics, medications, dose history, and alerts cards strictly for the selected patient. */
    private void refreshSelectedPatientViews() {
        medPreviewPanel.removeAll();
        activityPreviewPanel.removeAll();

        PillBoxController ctrl = app.getController();
        Patient[] linked = ctrl.getLinkedPatients(caregiver);
        String selectedId = app.getSelectedCaregiverPatientId();
        Patient selected = ctrl.getAuthorisedPatient(caregiver, selectedId);

        if (linked.length == 0) {
            selectedPatientBadge.setText("0 Linked Patients");
            selectedPatientBadge.setBackground(GuiTheme.WARNING_LIGHT);
            selectedPatientBadge.setForeground(GuiTheme.WARNING);
            selectionStatusLabel.setText(NO_LINKED_MESSAGE);
            clearMetrics("No linked patients");
            addEmptyHint(medPreviewPanel, NO_LINKED_MESSAGE + " Use \"Register Patient\" below to add one.");
            addEmptyHint(activityPreviewPanel, "No dose history or alerts to display.");
        } else if (selected == null) {
            selectedPatientBadge.setText(linked.length + " Linked Patients");
            selectedPatientBadge.setBackground(GuiTheme.PRIMARY_LIGHT);
            selectedPatientBadge.setForeground(GuiTheme.TEXT_MUTED);
            selectionStatusLabel.setText("Please select a linked patient above to view their private health and medication records.");
            clearMetrics("Select a patient");
            addEmptyHint(medPreviewPanel, "Select a patient from the dropdown above to view their medications and stock.");
            addEmptyHint(activityPreviewPanel, "Select a patient from the dropdown above to view their dose history and alerts.");
        } else {
            selectedPatientBadge.setText("Viewing: " + selected.getId() + " - " + selected.getName());
            selectedPatientBadge.setBackground(new Color(0xE1, 0xF0, 0xEF));
            selectedPatientBadge.setForeground(GuiTheme.PRIMARY);
            selectionStatusLabel.setText("Patient: " + selected.getName()
                    + "  |  ID: " + selected.getId()
                    + "  |  Username: " + selected.getUsername()
                    + "  |  Alarm Mode: " + selected.getAlarmMode());

            // 1. Medications & Stock (ownership-validated via controller)
            Medication[] meds = ctrl.getMedicationsFor(caregiver, selected.getId());
            int lowStock = 0;
            for (int i = 0; i < meds.length; i++) {
                if (meds[i].isLowStock()) {
                    lowStock++;
                }
            }
            medsMetricValue.setText(String.valueOf(meds.length));
            medsMetricSub.setText(lowStock > 0 ? (lowStock + " low stock") : "All stocked well");
            medsMetricValue.setForeground(lowStock > 0 ? GuiTheme.WARNING : GuiTheme.PRIMARY);

            medListHeading.setText("Medications & Stock  -  " + selected.getName() + " (" + selected.getId() + ")");
            if (meds.length == 0) {
                addEmptyHint(medPreviewPanel, "No medications assigned to " + selected.getName() + " yet.");
            } else {
                for (int i = 0; i < meds.length; i++) {
                    medPreviewPanel.add(buildMedicationRow(meds[i]));
                    if (i < meds.length - 1) {
                        medPreviewPanel.add(Box.createVerticalStrut(8));
                    }
                }
            }

            // 2. Adherence & Dose Logs (ownership-validated via controller)
            int[] adh = ctrl.getAdherenceSummaryFor(caregiver, selected.getId());
            int totalLogs = adh[0] + adh[1] + adh[2];
            int pct = (totalLogs == 0) ? 0 : (int) Math.round((100.0 * adh[0]) / totalLogs);
            adherenceMetricValue.setText(totalLogs == 0 ? "N/A" : (pct + "%"));
            adherenceMetricSub.setText("Taken " + adh[0] + " | Skip " + adh[1] + " | Miss " + adh[2]);

            // 3. Alerts (ownership-validated & filtered to selected patient via controller)
            String[][] patientAlerts = ctrl.getAlertsFor(caregiver, selected.getId());
            alertsMetricValue.setText(String.valueOf(patientAlerts.length));
            alertsMetricValue.setForeground(patientAlerts.length > 0 ? GuiTheme.ERROR : GuiTheme.SUCCESS);
            alertsMetricSub.setText(patientAlerts.length == 0 ? "No alerts" : "Recorded alerts");

            // 4. Recent Dose History & Alerts preview (max 3 of each for clean scannability)
            activityHeading.setText("Recent Dose History & Alerts  -  " + selected.getName());
            DoseLog[] logs = ctrl.getDoseLogsFor(caregiver, selected.getId());
            JLabel dosesSub = new JLabel("Latest Dose Records (" + logs.length + " total)");
            dosesSub.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.BOLD, 12));
            dosesSub.setForeground(GuiTheme.TEXT_DARK);
            dosesSub.setAlignmentX(LEFT_ALIGNMENT);
            activityPreviewPanel.add(dosesSub);
            activityPreviewPanel.add(Box.createVerticalStrut(6));

            if (logs.length == 0) {
                addEmptyHint(activityPreviewPanel, "No dose records yet for " + selected.getName() + ".");
            } else {
                int show = Math.min(3, logs.length);
                for (int i = 0; i < show; i++) {
                    activityPreviewPanel.add(buildDoseLogRow(logs[i]));
                    activityPreviewPanel.add(Box.createVerticalStrut(6));
                }
            }

            activityPreviewPanel.add(Box.createVerticalStrut(8));
            JLabel alertsSub = new JLabel("Latest Alerts (" + patientAlerts.length + " total)");
            alertsSub.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.BOLD, 12));
            alertsSub.setForeground(GuiTheme.TEXT_DARK);
            alertsSub.setAlignmentX(LEFT_ALIGNMENT);
            activityPreviewPanel.add(alertsSub);
            activityPreviewPanel.add(Box.createVerticalStrut(6));

            if (patientAlerts.length == 0) {
                addEmptyHint(activityPreviewPanel, "No alerts recorded for " + selected.getName() + ".");
            } else {
                int showA = Math.min(3, patientAlerts.length);
                for (int i = 0; i < showA; i++) {
                    activityPreviewPanel.add(buildAlertRow(patientAlerts[i][0], patientAlerts[i][2]));
                    if (i < showA - 1) {
                        activityPreviewPanel.add(Box.createVerticalStrut(6));
                    }
                }
            }
        }

        medPreviewPanel.revalidate();
        medPreviewPanel.repaint();
        activityPreviewPanel.revalidate();
        activityPreviewPanel.repaint();
        revalidate();
        repaint();
    }

    private void clearMetrics(String caption) {
        medsMetricValue.setText("-");
        medsMetricSub.setText(caption);
        medsMetricValue.setForeground(GuiTheme.TEXT_MUTED);
        adherenceMetricValue.setText("-");
        adherenceMetricSub.setText(caption);
        alertsMetricValue.setText("-");
        alertsMetricSub.setText(caption);
        alertsMetricValue.setForeground(GuiTheme.TEXT_MUTED);
        medListHeading.setText("Selected Patient Medications & Stock");
        activityHeading.setText("Recent Dose History & Alerts");
    }

    private static void addEmptyHint(JPanel container, String text) {
        JPanel box = GuiTheme.softSubCard();
        box.setLayout(new FlowLayout(FlowLayout.LEFT, 4, 2));
        box.setAlignmentX(LEFT_ALIGNMENT);
        box.add(GuiTheme.hint(text));
        container.add(box);
    }

    private static JPanel buildMedicationRow(Medication m) {
        JPanel row = GuiTheme.softSubCard();
        row.setLayout(new BorderLayout(10, 0));
        row.setAlignmentX(LEFT_ALIGNMENT);

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        JLabel title = new JLabel(m.getName() + "  (" + m.getDose() + ")");
        title.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.BOLD, 13));
        title.setForeground(GuiTheme.TEXT_DARK);
        JLabel sched = GuiTheme.hint("Time: " + m.getTime() + "  |  Days: " + m.getDays()
                + (m.getRemarks().isEmpty() ? "" : "  |  " + m.getRemarks()));
        left.add(title);
        left.add(Box.createVerticalStrut(2));
        left.add(sched);

        String status;
        Color bg;
        Color fg;
        if (m.getStock() <= 0) {
            status = "Out of Stock (0)";
            bg = GuiTheme.ERROR_LIGHT;
            fg = GuiTheme.ERROR;
        } else if (m.isLowStock()) {
            status = "Low Stock (" + m.getStock() + ")";
            bg = GuiTheme.WARNING_LIGHT;
            fg = GuiTheme.WARNING;
        } else {
            status = "In Stock (" + m.getStock() + ")";
            bg = GuiTheme.SUCCESS_LIGHT;
            fg = GuiTheme.SUCCESS;
        }
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
        right.setOpaque(false);
        right.add(GuiTheme.pillBadge(status, bg, fg));

        row.add(left, BorderLayout.CENTER);
        row.add(right, BorderLayout.EAST);
        return row;
    }

    private static JPanel buildDoseLogRow(DoseLog l) {
        JPanel row = GuiTheme.softSubCard();
        row.setLayout(new BorderLayout(10, 0));
        row.setAlignmentX(LEFT_ALIGNMENT);

        JLabel text = new JLabel(l.getDate() + "  " + l.getTime() + "   -   " + l.getMedName());
        text.setFont(GuiTheme.BODY_FONT);
        text.setForeground(GuiTheme.TEXT_DARK);

        String st = l.getStatus();
        Color bg = "TAKEN".equalsIgnoreCase(st) ? GuiTheme.SUCCESS_LIGHT
                : ("MISSED".equalsIgnoreCase(st) ? GuiTheme.ERROR_LIGHT : GuiTheme.WARNING_LIGHT);
        Color fg = "TAKEN".equalsIgnoreCase(st) ? GuiTheme.SUCCESS
                : ("MISSED".equalsIgnoreCase(st) ? GuiTheme.ERROR : GuiTheme.WARNING);

        row.add(text, BorderLayout.CENTER);
        row.add(GuiTheme.pillBadge(st, bg, fg), BorderLayout.EAST);
        return row;
    }

    private static JPanel buildAlertRow(String timestamp, String message) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setBackground(GuiTheme.ERROR_LIGHT);
        row.setOpaque(true);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xF0, 0xD1, 0xD4), 1, true),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        row.setAlignmentX(LEFT_ALIGNMENT);

        JLabel msg = new JLabel(message);
        msg.setFont(GuiTheme.BODY_FONT);
        msg.setForeground(GuiTheme.TEXT_DARK);
        JLabel time = GuiTheme.hint(timestamp);
        row.add(msg, BorderLayout.CENTER);
        row.add(time, BorderLayout.EAST);
        return row;
    }

    // ==================== NAVIGATION GUARD & ACTIONS ====================

    private boolean ensurePatientSelected(String actionTitle) {
        if (caregiver == null) {
            return false;
        }
        Patient[] linked = app.getController().getLinkedPatients(caregiver);
        if (linked.length == 0) {
            GuiDialog.showWarning(this, actionTitle,
                    NO_LINKED_MESSAGE + "\nPlease register a patient first.");
            return false;
        }
        String pid = app.getSelectedCaregiverPatientId();
        if (app.getController().getAuthorisedPatient(caregiver, pid) == null) {
            GuiDialog.showWarning(this, "Select a Patient",
                    "Please select a linked patient from the dropdown at the top of the dashboard first.");
            return false;
        }
        return true;
    }

    private void openReports() {
        if (ensurePatientSelected("Weekly Report & AI")) {
            app.openReportsFor(caregiver);
        }
    }

    private void openStock() {
        if (ensurePatientSelected("Medicine Stock")) {
            app.openStockFor(caregiver);
        }
    }

    private void openAlerts() {
        if (ensurePatientSelected("Alerts")) {
            app.openAlertsFor(caregiver);
        }
    }

    private void openHealthImages() {
        if (ensurePatientSelected("Health Images")) {
            app.openHealthImagesFor(caregiver);
        }
    }

    private void openHealthHistory() {
        if (ensurePatientSelected("Health Image History")) {
            app.openHealthHistoryFor(caregiver);
        }
    }

    private void openTCMHistory() {
        if (ensurePatientSelected("TCM Wellness History")) {
            app.openTCMHistoryFor(caregiver);
        }
    }

    private void openLogs() {
        if (ensurePatientSelected("Dose Log")) {
            app.openLogsFor(caregiver);
        }
    }

    // ==================== DIALOGS ====================

    private void registerPatientDialog() {
        String generatedId = GuiRegisterPanel.nextPatientId(app.getController());
        if (generatedId == null) {
            GuiDialog.showError(this, "Register Patient", "No free patient IDs left.");
            return;
        }

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField name = GuiTheme.textField(12);
        JTextField username = GuiTheme.textField(12);
        JPasswordField pw = GuiTheme.passwordField(12);
        pw.setEchoChar('*');
        JComboBox<String> alarmMode = new JComboBox<>(new String[]{"LOUD", "VIBRATE", "BOTH"});
        alarmMode.setFont(GuiTheme.BODY_FONT);
        alarmMode.setBackground(GuiTheme.CARD);
        alarmMode.setForeground(GuiTheme.TEXT_DARK);

        JLabel idShow = new JLabel(generatedId);
        idShow.setFont(GuiTheme.BODY_FONT);
        gbc.gridx = 0; gbc.gridy = 0; form.add(GuiTheme.label("Patient ID (auto-generated)"), gbc);
        gbc.gridx = 1; gbc.gridy = 0; form.add(idShow, gbc);
        gbc.gridx = 0; gbc.gridy = 1; form.add(GuiTheme.label("Patient name"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; form.add(name, gbc);
        gbc.gridx = 0; gbc.gridy = 2; form.add(GuiTheme.label("Username (for login, unique)"), gbc);
        gbc.gridx = 1; gbc.gridy = 2; form.add(username, gbc);
        gbc.gridx = 0; gbc.gridy = 3; form.add(GuiTheme.label("Password (min 4 chars)"), gbc);
        gbc.gridx = 1; gbc.gridy = 3; form.add(pw, gbc);
        gbc.gridx = 0; gbc.gridy = 4; form.add(GuiTheme.label("Alarm mode"), gbc);
        gbc.gridx = 1; gbc.gridy = 4; form.add(alarmMode, gbc);

        if (!GuiDialog.showForm(this, "Register Patient",
                "Create a linked patient account under your caregiver profile",
                form, "Register", "Cancel", GuiTheme.ButtonTone.SAGE_GREEN)) {
            return;
        }

        String chosenUsername = username.getText().trim();
        if (!InputHelper.isValidId(chosenUsername)) {
            GuiDialog.showError(this, "Register Patient",
                    "Username must be 3-10 letters/digits with no spaces or '|'.");
            return;
        }
        if (app.getController().findUserByLogin(chosenUsername) != null) {
            GuiDialog.showError(this, "Register Patient",
                    "Username '" + chosenUsername + "' is already taken. Please choose another.");
            return;
        }

        try {
            String result = app.getController().registerPatient(caregiver, generatedId,
                    name.getText().trim(), new String(pw.getPassword()),
                    (String) alarmMode.getSelectedItem());
            Patient newPatient = app.getController().findPatient(generatedId);
            if (newPatient != null) {
                newPatient.setUsername(chosenUsername);
                app.getController().saveAll();
            }
            GuiDialog.showSuccess(this, "Patient Registered",
                    result + "\n\nUsername: " + chosenUsername
                            + "\nPatient ID (for reference): " + generatedId
                            + "\n(Log in with the username and password.)");
            rebuildPatientSelector(generatedId);
        } catch (PillBoxException e) {
            GuiDialog.showError(this, "Registration Failed", e.getMessage());
        }
    }

    private void addMedicineDialog() {
        if (!ensurePatientSelected("Add Medicine")) {
            return;
        }
        Patient selectedPatient = app.getController().getAuthorisedPatient(
                caregiver, app.getSelectedCaregiverPatientId());
        if (selectedPatient == null) {
            return;
        }

        String generatedMedId = app.getController().nextMedicineId();
        if (generatedMedId == null) {
            GuiDialog.showError(this, "Add Medicine", "No free medicine IDs left.");
            return;
        }

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel patientShow = new JLabel(selectedPatient.getId() + " - " + selectedPatient.getName());
        patientShow.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.BOLD, 13));
        patientShow.setForeground(GuiTheme.PRIMARY);
        JLabel medIdShow = new JLabel(generatedMedId);
        medIdShow.setFont(GuiTheme.BODY_FONT);
        medIdShow.setForeground(GuiTheme.TEXT_DARK);

        JTextField name = GuiTheme.textField(12);
        JTextField dose = GuiTheme.textField(12);
        JTextField time = GuiTheme.textField(12);
        time.setText("08:00");
        JTextField days = GuiTheme.textField(12);
        days.setText("DAILY");
        JTextField stock = GuiTheme.textField(12);
        stock.setText("10");
        JTextField remarks = GuiTheme.textField(12);

        gbc.gridx = 0; gbc.gridy = 0; form.add(GuiTheme.label("Selected patient"), gbc);
        gbc.gridx = 1; gbc.gridy = 0; form.add(patientShow, gbc);
        gbc.gridx = 0; gbc.gridy = 1; form.add(GuiTheme.label("Medicine ID (auto-generated)"), gbc);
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

        if (!GuiDialog.showForm(this, "Add Medicine",
                "Assign a scheduled medication to " + selectedPatient.getName(),
                form, "Add Medicine", "Cancel", GuiTheme.ButtonTone.MINT_GREEN)) {
            return;
        }

        int stockValue;
        try {
            stockValue = Integer.parseInt(stock.getText().trim());
        } catch (NumberFormatException nfe) {
            GuiDialog.showError(this, "Invalid Input", "Stock must be a whole number.");
            return;
        }

        try {
            String result = app.getController().addMedicine(caregiver,
                    selectedPatient.getId(), generatedMedId,
                    name.getText().trim(), dose.getText().trim(),
                    time.getText().trim(), days.getText().trim(),
                    stockValue, remarks.getText().trim());
            GuiDialog.showSuccess(this, "Medicine Added", result);
            app.refreshStockTable();
            refreshSelectedPatientViews();
        } catch (PillBoxException e) {
            GuiDialog.showError(this, "Could Not Add Medicine", e.getMessage());
        }
    }
}
