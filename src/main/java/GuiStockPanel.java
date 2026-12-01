import java.awt.BorderLayout;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Medicine Stock screen (GUI phase, Member 3 - caregiver section).
 *
 * Shows all medicines of the logged-in caregiver's linked patients in a
 * read-only Soft Sage JTable (via GuiTableKit): id, name, patient,
 * current stock and stock status.
 * Restocking is done through controller.restockMedicine(...) - the table
 * itself stays read-only so no stock value can be edited directly.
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

    /** Parallel arrays: the real patient/medicine ids per table row, used
     *  by the Restock action (all validation happens in the controller). */
    private String[] rowPatientIds = new String[0];
    private String[] rowMedIds = new String[0];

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

        // ---- actions: restock the selected row + back ----
        JPanel nav = new JPanel();
        nav.setOpaque(false);
        JButton restock = GuiTheme.menuButton("Restock selected medicine", e -> restockSelected());
        nav.add(restock);
        nav.add(Box.createHorizontalStrut(12));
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
        // First count the rows so the parallel id arrays fit exactly.
        int total = 0;
        for (int i = 0; i < caregiver.getPatientCount(); i++) {
            Patient p = app.getController().findPatient(caregiver.getPatientId(i));
            if (p != null) {
                total += p.getMedCount();
            }
        }
        rowPatientIds = new String[total];
        rowMedIds = new String[total];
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
                rowPatientIds[rows] = pid;
                rowMedIds[rows] = med.getId();
                model.addRow(new Object[]{
                        med.getId(), med.getName(), patientLabel, stock, status});
                rows++;
            }
        }
        emptyLabel.setText(rows == 0
                ? "No medicines yet. Use \"Add medicine\" on the caregiver menu to register one."
                : " ");
    }

    /**
     * Restock dialog for the selected table row. Shows the medicine name and
     * current stock, asks for a positive whole number, then delegates to
     * controller.restockMedicine(...) (which validates ownership, quantity
     * and capacity, and persists). The table refreshes on success, so the
     * new stock and status appear immediately.
     */
    private void restockSelected() {
        if (caregiver == null) {
            JOptionPane.showMessageDialog(this, "Please log in as a caregiver first.",
                    "Not logged in", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int selected = table.getSelectedRow();
        if (selected < 0 || selected >= rowMedIds.length) {
            JOptionPane.showMessageDialog(this,
                    "Please select a medicine row in the table first.",
                    "No medicine selected", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String patientId = rowPatientIds[selected];
        String medId = rowMedIds[selected];
        Medication med = app.getController().findPatient(patientId).findMedication(medId);
        if (med == null) {
            JOptionPane.showMessageDialog(this, "The selected medicine no longer exists.",
                    "Restock", JOptionPane.ERROR_MESSAGE);
            refreshTable();
            return;
        }

        // Dialog: medicine name + current stock + quantity input.
        String input = JOptionPane.showInputDialog(this,
                "Restock " + med.getName() + " (" + patientId + ")\n"
                + "Current stock: " + med.getStock() + " pills\n\n"
                + "Quantity to add (positive whole number):",
                "Restock medicine", JOptionPane.QUESTION_MESSAGE);
        if (input == null) return;   // cancelled
        input = input.trim();
        int quantity;
        try {
            quantity = Integer.parseInt(input);
        } catch (NumberFormatException nfe) {
            JOptionPane.showMessageDialog(this, "Please enter a positive whole number.",
                    "Invalid quantity", JOptionPane.ERROR_MESSAGE);
            return;
        }

        try {
            String result = app.getController().restockMedicine(caregiver, patientId, medId, quantity);
            JOptionPane.showMessageDialog(this, result, "Restock successful",
                    JOptionPane.INFORMATION_MESSAGE);
            refreshTable();   // new stock + status appear immediately
        } catch (PillBoxException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Could not restock",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}
