import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.Dimension;

/**
 * Dose log screen (GUI phase, Member 3 - caregiver section).
 *
 * Shows the recorded dose history of the logged-in caregiver's patients in
 * a Soft Sage JTable: date, time, patient (id - name), medicine name and
 * status (TAKEN / SKIPPED / MISSED as coloured pills). Rows come straight
 * from the controller's existing DoseLog array (same records and filter as
 * getDoseLogText - c.looksAfter), shown LATEST FIRST: logs are appended
 * chronologically, so the newest entries are at the end of the array and
 * are listed from the back. Read-only; refreshed whenever opened.
 */
public class GuiLogsPanel extends JPanel {

    private final GuiMain app;
    private Caregiver caregiver;

    private final JLabel headerLabel = new JLabel(" ", JLabel.CENTER);
    private final JLabel emptyLabel = new JLabel(" ", JLabel.CENTER);
    private final DefaultTableModel model = GuiTableKit.readOnlyModel(
            new Object[]{"Date", "Time", "Patient", "Medicine", "Status"});
    private final JTable table = GuiTableKit.styledTable(model);

    public GuiLogsPanel(GuiMain app) {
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

        // Suggested column widths: compact date/time, readable patient/medicine.
        table.getColumnModel().getColumn(0).setPreferredWidth(95);
        table.getColumnModel().getColumn(1).setPreferredWidth(65);
        table.getColumnModel().getColumn(2).setPreferredWidth(130);
        table.getColumnModel().getColumn(3).setPreferredWidth(140);
        table.getColumnModel().getColumn(4).setPreferredWidth(90);
        GuiTableKit.zebraAllColumns(table, false);
        // Status column: TAKEN/SKIPPED/MISSED as coloured pills.
        table.getColumnModel().getColumn(4).setCellRenderer(new GuiTableKit.StatusRenderer());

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
        headerLabel.setText("Dose Log - " + c.getName());
        refreshTable();
    }

    /** Rebuilds the rows from the controller's DoseLog array (this
     *  caregiver's patients only), latest record first. */
    public void refreshTable() {
        model.setRowCount(0);
        if (caregiver == null) {
            emptyLabel.setText("Not logged in.");
            return;
        }
        PillBoxController controller = app.getController();
        int rows = 0;
        // Logs are appended chronologically, so walk from the END backwards
        // to show the latest records first (string dates would also sort).
        for (int i = controller.getLogCount() - 1; i >= 0; i--) {
            DoseLog l = controller.getLog(i);
            if (!caregiver.looksAfter(l.getPatientId())) {
                continue;
            }
            Patient p = controller.findPatient(l.getPatientId());
            String patientLabel = (p == null) ? l.getPatientId()
                    : l.getPatientId() + " - " + p.getName();
            model.addRow(new Object[]{
                    l.getDate(), l.getTime(), patientLabel, l.getMedName(), l.getStatus()});
            rows++;
        }
        emptyLabel.setText(rows == 0 ? "No dose records yet." : " ");
    }
}
