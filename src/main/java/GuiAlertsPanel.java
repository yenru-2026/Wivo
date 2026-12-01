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

    private final JLabel headerLabel = new JLabel(" ", JLabel.CENTER);
    private final JLabel emptyLabel = new JLabel(" ", JLabel.CENTER);
    private final DefaultTableModel model = GuiTableKit.readOnlyModel(
            new Object[]{"Date & Time", "Patient", "Alert Message"});
    private final JTable table = GuiTableKit.styledTable(model);

    public GuiAlertsPanel(GuiMain app) {
        this.app = app;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        headerLabel.setFont(GuiTheme.TITLE_FONT);
        headerLabel.setForeground(GuiTheme.TEXT_DARK);
        headerLabel.setAlignmentX(CENTER_ALIGNMENT);
        add(Box.createVerticalStrut(14));
        add(headerLabel);
        add(Box.createVerticalStrut(12));

        JPanel card = GuiTheme.card(480, 330);
        card.setLayout(new java.awt.BorderLayout());

        // Suggested column widths: compact timestamp, readable patient/message.
        table.getColumnModel().getColumn(0).setPreferredWidth(130);
        table.getColumnModel().getColumn(1).setPreferredWidth(120);
        table.getColumnModel().getColumn(2).setPreferredWidth(220);
        GuiTableKit.zebraAllColumns(table, false);

        card.add(GuiTableKit.cardScroll(table), java.awt.BorderLayout.CENTER);

        emptyLabel.setFont(GuiTheme.BODY_FONT);
        emptyLabel.setForeground(GuiTheme.TEXT_MUTED);
        emptyLabel.setAlignmentX(CENTER_ALIGNMENT);
        card.add(emptyLabel, java.awt.BorderLayout.SOUTH);

        add(card);

        add(Box.createVerticalStrut(14));

        JPanel nav = new JPanel();
        nav.setOpaque(false);
        JButton back = GuiTheme.secondaryButton("Back");
        back.addActionListener(e -> app.showScreen(GuiMain.CAREGIVER));
        nav.add(back);
        add(nav);

        add(Box.createVerticalGlue());
    }

    /** Called by GuiMain/the caregiver screen when this page is opened. */
    public void openFor(Caregiver c) {
        this.caregiver = c;
        headerLabel.setText("Caregiver Alerts - " + c.getName());
        refreshTable();
    }

    /** Rebuilds the rows from the alert file (this caregiver only). */
    public void refreshTable() {
        model.setRowCount(0);
        if (caregiver == null) {
            emptyLabel.setText("Not logged in.");
            return;
        }
        int rows = 0;
        File file = new File(AlertManager.ALERT_FILE);
        if (file.exists()) {
            try (Scanner sc = new Scanner(file)) {
                while (sc.hasNextLine()) {
                    // Same line format and filter as getAlertsText():
                    // timestamp|caregiverId|message
                    String[] p = sc.nextLine().split("\\|", -1);
                    if (p.length >= 3 && p[1].equals(caregiver.getId())) {
                        // The message starts with the patient's name; resolve it
                        // to "P001 - Ali" where possible for the patient column.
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

    /** Extracts the patient name from an alert message and resolves it to
     *  "P00x - Name"; falls back to the raw name when the id is unknown. */
    private String resolvePatient(String message) {
        if (message == null || message.isEmpty()) {
            return "-";
        }
        // Alerts are phrased as "<Name> missed ...", "Low stock: <Name> ..." or
        // "EMERGENCY: <Name> pressed ...".
        String name = message;
        if (name.startsWith("EMERGENCY: ")) {
            name = name.substring("EMERGENCY: ".length());
        }
        int end = name.indexOf(' ');
        name = end > 0 ? name.substring(0, end) : name;
        name = name.replace(".", "").replace(",", "").trim();
        // Find the patient by name via the controller (small dataset).
        PillBoxController controller = app.getController();
        for (int i = 0; i < controller.getPatientCount(); i++) {
            Patient p = controller.getPatient(i);
            if (p.getName().equalsIgnoreCase(name)) {
                return p.getId() + " - " + p.getName();
            }
        }
        return name;
    }
}
