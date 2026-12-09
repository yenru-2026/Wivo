import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Dose History / Dose Log screen styled in the Clinical Calm Bento UI.
 *
 * Supports BOTH roles cleanly with privacy enforcement:
 *  - PATIENT mode (openFor(Patient)): shows ONLY that patient's own dose records
 *    (latest first), with Taken / Skipped / Missed summary pills and role-aware
 *    Back navigation returning to Patient Dashboard.
 *  - CAREGIVER mode (openFor(Caregiver)): shows linked patients' dose records
 *    (caregiver.looksAfter check), latest first, with Back returning to Caregiver Dashboard.
 *
 * Uses plain loops and arrays only (zero Java Collections).
 */
public class GuiLogsPanel extends JPanel {

    private final GuiMain app;
    private Patient patient;
    private Caregiver caregiver;
    private String selectedPatientId;
    private boolean caregiverMode = false;

    private final JLabel headerLabel = new JLabel("Dose History");
    private final JLabel takenPill = GuiTheme.pillBadge("Taken: 0", GuiTheme.SUCCESS_LIGHT, GuiTheme.SUCCESS);
    private final JLabel skippedPill = GuiTheme.pillBadge("Skipped: 0", GuiTheme.WARNING_LIGHT, GuiTheme.WARNING);
    private final JLabel missedPill = GuiTheme.pillBadge("Missed: 0", GuiTheme.ERROR_LIGHT, GuiTheme.ERROR);
    private final JLabel emptyLabel = new JLabel(" ", JLabel.CENTER);

    private final DefaultTableModel model = GuiTableKit.readOnlyModel(
            new Object[]{"Date", "Time", "Patient", "Medicine", "Status"});
    private final JTable table = GuiTableKit.styledTable(model);

    public GuiLogsPanel(GuiMain app) {
        this.app = app;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        add(Box.createVerticalStrut(6));
        add(GuiTheme.pageHeader(headerLabel,
                "Recorded medication doses shown newest first",
                "<  Back", e -> app.goBackOr(caregiverMode ? GuiMain.CAREGIVER : GuiMain.PATIENT)));
        add(Box.createVerticalStrut(10));

        // ---- Summary metrics strip ----
        JPanel summaryRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        summaryRow.setOpaque(false);
        summaryRow.setMaximumSize(new Dimension(680, 36));
        summaryRow.setAlignmentX(CENTER_ALIGNMENT);
        summaryRow.add(takenPill);
        summaryRow.add(skippedPill);
        summaryRow.add(missedPill);
        add(summaryRow);
        add(Box.createVerticalStrut(10));

        // ---- Bento table card ----
        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(0, 8));
        card.setPreferredSize(new Dimension(660, 380));
        card.setMaximumSize(new Dimension(680, 420));
        card.setAlignmentX(CENTER_ALIGNMENT);

        table.getColumnModel().getColumn(0).setPreferredWidth(95);
        table.getColumnModel().getColumn(1).setPreferredWidth(65);
        table.getColumnModel().getColumn(2).setPreferredWidth(135);
        table.getColumnModel().getColumn(3).setPreferredWidth(160);
        table.getColumnModel().getColumn(4).setPreferredWidth(95);
        GuiTableKit.zebraAllColumns(table, false);
        table.getColumnModel().getColumn(4).setCellRenderer(new GuiTableKit.StatusRenderer());

        card.add(GuiTableKit.cardScroll(table), BorderLayout.CENTER);

        emptyLabel.setFont(GuiTheme.BODY_FONT);
        emptyLabel.setForeground(GuiTheme.TEXT_MUTED);
        card.add(emptyLabel, BorderLayout.SOUTH);
        add(card);

        add(Box.createVerticalStrut(14));

        // ---- Consistent bottom navigation row ----
        JPanel nav = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        nav.setOpaque(false);
        nav.setMaximumSize(new Dimension(680, 46));
        JButton back = GuiTheme.pillButton(
                "<  Back to Dashboard", GuiTheme.CARD, GuiTheme.TEXT_DARK, GuiTheme.BORDER);
        back.addActionListener(e -> app.goBackOr(caregiverMode ? GuiMain.CAREGIVER : GuiMain.PATIENT));
        nav.add(back);
        add(nav);

        add(Box.createVerticalGlue());
    }

    /** Opens Dose History for a logged-in patient (self-only records). */
    public void openFor(Patient p) {
        this.patient = p;
        this.caregiver = null;
        this.selectedPatientId = null;
        this.caregiverMode = false;
        headerLabel.setText("Dose History - " + p.getName());
        refreshTable();
    }

    /** Opens Dose Log for a logged-in caregiver (all linked patients). */
    public void openFor(Caregiver c) {
        openFor(c, null);
    }

    /** Opens Dose Log for a logged-in caregiver filtered strictly to selectedPatientId. */
    public void openFor(Caregiver c, String patientId) {
        this.caregiver = c;
        this.patient = null;
        this.selectedPatientId = patientId;
        this.caregiverMode = true;
        Patient selected = app.getController().getAuthorisedPatient(c, patientId);
        if (selected != null) {
            headerLabel.setText("Dose Log - " + selected.getName() + " (" + selected.getId() + ")");
        } else {
            headerLabel.setText("Dose Log - " + c.getName());
        }
        refreshTable();
    }

    /** Rebuilds the rows from the controller's DoseLog array, newest first. */
    public void refreshTable() {
        model.setRowCount(0);
        int taken = 0;
        int skipped = 0;
        int missed = 0;
        int rows = 0;

        if (!caregiverMode && patient == null) {
            emptyLabel.setText("Not logged in.");
            updatePills(0, 0, 0);
            return;
        }
        if (caregiverMode && caregiver == null) {
            emptyLabel.setText("Not logged in.");
            updatePills(0, 0, 0);
            return;
        }

        PillBoxController controller = app.getController();
        if (caregiverMode && selectedPatientId != null && !selectedPatientId.isEmpty()) {
            DoseLog[] filtered = controller.getDoseLogsFor(caregiver, selectedPatientId);
            Patient p = controller.getAuthorisedPatient(caregiver, selectedPatientId);
            String patientLabel = (p == null) ? selectedPatientId : (p.getId() + " - " + p.getName());
            for (int i = 0; i < filtered.length; i++) {
                DoseLog l = filtered[i];
                String status = l.getStatus();
                if ("TAKEN".equalsIgnoreCase(status)) taken++;
                else if ("SKIPPED".equalsIgnoreCase(status)) skipped++;
                else if ("MISSED".equalsIgnoreCase(status)) missed++;
                model.addRow(new Object[]{
                        l.getDate(), l.getTime(), patientLabel, l.getMedName(), status});
                rows++;
            }
        } else {
            for (int i = controller.getLogCount() - 1; i >= 0; i--) {
                DoseLog l = controller.getLog(i);
                if (caregiverMode) {
                    if (!caregiver.looksAfter(l.getPatientId())) {
                        continue;
                    }
                } else {
                    if (!patient.getId().equals(l.getPatientId())) {
                        continue;
                    }
                }
                Patient p = controller.findPatient(l.getPatientId());
                String patientLabel = (p == null) ? l.getPatientId()
                        : l.getPatientId() + " - " + p.getName();
                String status = l.getStatus();
                if ("TAKEN".equalsIgnoreCase(status)) taken++;
                else if ("SKIPPED".equalsIgnoreCase(status)) skipped++;
                else if ("MISSED".equalsIgnoreCase(status)) missed++;

                model.addRow(new Object[]{
                        l.getDate(), l.getTime(), patientLabel, l.getMedName(), status});
                rows++;
            }
        }
        updatePills(taken, skipped, missed);
        emptyLabel.setText(rows == 0 ? "No dose history recorded yet." : " ");
    }

    private void updatePills(int taken, int skipped, int missed) {
        takenPill.setText("Taken: " + taken);
        skippedPill.setText("Skipped: " + skipped);
        missedPill.setText("Missed: " + missed);
    }
}
