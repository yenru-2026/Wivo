import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.File;
import java.util.Scanner;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Caregiver alerts screen (GUI phase, Member 3 - caregiver section).
 *
 * Shows this caregiver's saved alerts in a Soft Sage JTable: date & time
 * (the alert's saved timestamp - simulated time for medication events),
 * patient (id - name) and the message. Reads the same alert file and uses
 * the same line format and caregiver filter as the existing
 * controller.getAlertsText(); patient names come from the controller.
 * Read-only; refreshed whenever opened. Pure presentation.
 */
public class GuiAlertsPanel extends JPanel {

    private final GuiMain app;
    private Caregiver caregiver;
    private String selectedPatientId;

    private final JLabel headerLabel = new JLabel(" ", JLabel.CENTER);
    private final JLabel emptyLabel = new JLabel(" ", JLabel.CENTER);
    private final DefaultTableModel model = GuiTableKit.readOnlyModel(
            new Object[]{"Date & Time", "Patient", "Alert Message"});
    private final JTable table = GuiTableKit.styledTable(model);

    public GuiAlertsPanel(GuiMain app) {
        this.app = app;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        add(Box.createVerticalStrut(6));
        add(GuiTheme.pageHeader(headerLabel,
                "Missed-dose, low-stock, and emergency notifications for your linked patients",
                "<  Back", e -> app.goBackOr(GuiMain.CAREGIVER)));
        add(Box.createVerticalStrut(12));

        JPanel card = GuiTheme.card();
        card.setPreferredSize(new Dimension(660, 380));
        card.setMaximumSize(new Dimension(680, 420));
        card.setAlignmentX(CENTER_ALIGNMENT);
        card.setLayout(new BorderLayout(0, 8));

        table.getColumnModel().getColumn(0).setPreferredWidth(135);
        table.getColumnModel().getColumn(1).setPreferredWidth(125);
        table.getColumnModel().getColumn(2).setPreferredWidth(300);
        GuiTableKit.zebraAllColumns(table, false);

        card.add(GuiTableKit.cardScroll(table), BorderLayout.CENTER);

        emptyLabel.setFont(GuiTheme.BODY_FONT);
        emptyLabel.setForeground(GuiTheme.TEXT_MUTED);
        emptyLabel.setAlignmentX(CENTER_ALIGNMENT);
        card.add(emptyLabel, BorderLayout.SOUTH);

        add(card);
        add(Box.createVerticalStrut(14));

        JPanel nav = new JPanel(new FlowLayout(FlowLayout.CENTER));
        nav.setOpaque(false);
        nav.setMaximumSize(new Dimension(680, 46));
        JButton back = GuiTheme.pillButton(
                "<  Back to Dashboard", GuiTheme.CARD, GuiTheme.TEXT_DARK, GuiTheme.BORDER);
        back.addActionListener(e -> app.goBackOr(GuiMain.CAREGIVER));
        nav.add(back);
        add(nav);

        add(Box.createVerticalGlue());
    }

    /** Called by GuiMain/the caregiver screen when this page is opened. */
    public void openFor(Caregiver c) {
        openFor(c, null);
    }

    /** Opens Alerts filtered strictly to selectedPatientId (or all linked alerts if null). */
    public void openFor(Caregiver c, String patientId) {
        this.caregiver = c;
        this.selectedPatientId = patientId;
        Patient selected = app.getController().getAuthorisedPatient(c, patientId);
        if (selected != null) {
            headerLabel.setText("Caregiver Alerts - " + selected.getName() + " (" + selected.getId() + ")");
        } else {
            headerLabel.setText("Caregiver Alerts - " + c.getName());
        }
        refreshTable();
    }

    /** Rebuilds the rows from the alert file (filtered strictly by selected linked patient). */
    public void refreshTable() {
        model.setRowCount(0);
        if (caregiver == null) {
            emptyLabel.setText("Not logged in.");
            return;
        }
        int rows = 0;
        if (selectedPatientId != null && !selectedPatientId.isEmpty()) {
            String[][] filtered = app.getController().getAlertsFor(caregiver, selectedPatientId);
            for (int i = 0; i < filtered.length; i++) {
                model.addRow(new Object[]{filtered[i][0], filtered[i][1], filtered[i][2]});
                rows++;
            }
            emptyLabel.setText(rows == 0 ? "No alerts yet for this patient." : " ");
            return;
        }

        File file = new File(AlertManager.ALERT_FILE);
        if (file.exists()) {
            try (Scanner sc = new Scanner(file)) {
                while (sc.hasNextLine()) {
                    String[] p = sc.nextLine().split("\\|", -1);
                    if (p.length >= 3 && p[1].equals(caregiver.getId())) {
                        String patient = resolvePatient(p[2]);
                        String message = p[2];
                        model.addRow(new Object[]{p[0], patient, message});
                        rows++;
                    }
                }
            } catch (java.io.IOException e) {
                emptyLabel.setText("Could not read the alert file.");
                return;
            }
        }
        emptyLabel.setText(rows == 0 ? "No alerts yet." : " ");
    }

    /** Resolves an alert message to "P00x - Name" using the shared controller matcher
     *  across this caregiver's linked patients (handles missed, low-stock, emergency,
     *  and multi-word names). */
    private String resolvePatient(String message) {
        if (message == null || message.isEmpty()) {
            return "-";
        }
        Patient[] linked = app.getController().getLinkedPatients(caregiver);
        for (int i = 0; i < linked.length; i++) {
            if (PillBoxController.alertMatchesPatient(message, linked[i])) {
                return linked[i].getId() + " - " + linked[i].getName();
            }
        }
        return "-";
    }
}
