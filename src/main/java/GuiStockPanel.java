import java.awt.BorderLayout;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Medicine Stock screen (GUI phase, Member 3 - caregiver section).
 *
 * Shows all medicines of the logged-in caregiver's linked patients in a
 * read-only Soft Sage JTable (via GuiTableKit): id, name, patient,
 * current stock and stock status.
 * Data comes only from existing backend accessors (caregiver.getPatientId,
 * controller.findPatient, patient.getMedication); the stock level and
 * low-stock rules stay in the backend (Medication.getStock/isLowStock).
 * Refreshed whenever it is opened, so newly added medicines appear.
 */
public class GuiStockPanel extends JPanel {

    private final GuiMain app;
    private Caregiver caregiver;

    private final JLabel headerLabel = new JLabel(" ", JLabel.CENTER);
    private final JLabel emptyLabel = new JLabel(" ", JLabel.CENTER);
    private final DefaultTableModel model = GuiTableKit.readOnlyModel(
            new Object[]{"Medicine ID", "Medicine Name", "Patient", "Stock", "Status"});
    private final JTable table = GuiTableKit.styledTable(model);

    public GuiStockPanel(GuiMain app) {
        this.app = app;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        headerLabel.setFont(GuiTheme.TITLE_FONT);
        headerLabel.setForeground(GuiTheme.TEXT_DARK);
        headerLabel.setAlignmentX(CENTER_ALIGNMENT);
        add(Box.createVerticalStrut(14));
        add(headerLabel);
        add(Box.createVerticalStrut(12));

        // ---- table card ----
        JPanel card = GuiTheme.card(480, 330);
        card.setLayout(new BorderLayout());

        // Centre-align the ID and Stock columns (Status is a centred pill).
        GuiTableKit.ZebraRenderer centre = new GuiTableKit.ZebraRenderer();
        centre.setHorizontalAlignment(JLabel.CENTER);
        GuiTableKit.ZebraRenderer centreStock = new GuiTableKit.ZebraRenderer();
        centreStock.setHorizontalAlignment(JLabel.CENTER);
        table.getColumnModel().getColumn(0).setCellRenderer(centre);
        table.getColumnModel().getColumn(1).setCellRenderer(new GuiTableKit.ZebraRenderer());
        table.getColumnModel().getColumn(2).setCellRenderer(new GuiTableKit.ZebraRenderer());
        table.getColumnModel().getColumn(3).setCellRenderer(centreStock);
        table.getColumnModel().getColumn(4).setCellRenderer(new GuiTableKit.StatusRenderer());

        // Suggested column widths: readable names, compact ids/numbers.
        table.getColumnModel().getColumn(0).setPreferredWidth(90);
        table.getColumnModel().getColumn(1).setPreferredWidth(150);
        table.getColumnModel().getColumn(2).setPreferredWidth(150);
        table.getColumnModel().getColumn(3).setPreferredWidth(60);
        table.getColumnModel().getColumn(4).setPreferredWidth(90);

        card.add(GuiTableKit.cardScroll(table), BorderLayout.CENTER);

        // Empty-state message (shown instead of rows when there is nothing).
        emptyLabel.setFont(GuiTheme.BODY_FONT);
        emptyLabel.setForeground(GuiTheme.TEXT_MUTED);
        emptyLabel.setAlignmentX(CENTER_ALIGNMENT);
        card.add(emptyLabel, BorderLayout.SOUTH);

        add(card);

        add(Box.createVerticalStrut(14));

        // ---- back to the caregiver dashboard ----
        JPanel nav = new JPanel();
        nav.setOpaque(false);
        JButton back = GuiTheme.secondaryButton("Back");
        back.addActionListener(e -> app.showScreen(GuiMain.CAREGIVER));
        nav.add(back);
        add(nav);

        add(Box.createVerticalGlue());
    }

    /** Called by the caregiver screen / GuiMain when this page is opened. */
    public void openFor(Caregiver c) {
        this.caregiver = c;
        headerLabel.setText("Medicine Stock - " + c.getName());
        refreshTable();
    }

    /** Rebuilds all rows from the backend (only this caregiver's patients). */
    public void refreshTable() {
        model.setRowCount(0);
        if (caregiver == null) {
            emptyLabel.setText("Not logged in.");
            return;
        }
        int rows = 0;
        for (int i = 0; i < caregiver.getPatientCount(); i++) {
            String pid = caregiver.getPatientId(i);
            Patient p = app.getController().findPatient(pid);
            if (p == null) continue;
            String patientLabel = pid + " - " + p.getName();
            for (int m = 0; m < p.getMedCount(); m++) {
                Medication med = p.getMedication(m);
                int stock = med.getStock();
                String status;
                if (stock <= 0) status = "Out of Stock";
                else if (med.isLowStock()) status = "Low Stock";
                else status = "In Stock";
                model.addRow(new Object[]{
                        med.getId(), med.getName(), patientLabel, stock, status});
                rows++;
            }
        }
        emptyLabel.setText(rows == 0
                ? "No medicines yet. Use \"Add medicine\" on the caregiver menu to register one."
                : " ");
    }
}
