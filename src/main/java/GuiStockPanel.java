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
    private String selectedPatientId;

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

        add(Box.createVerticalStrut(6));
        add(GuiTheme.pageHeader(headerLabel,
                "Review medication stock levels for linked patients and restock pills",
                "<  Back", e -> app.goBackOr(GuiMain.CAREGIVER)));
        add(Box.createVerticalStrut(12));

        // ---- Bento table card ----
        JPanel card = GuiTheme.card();
        card.setPreferredSize(new Dimension(660, 380));
        card.setMaximumSize(new Dimension(680, 420));
        card.setAlignmentX(CENTER_ALIGNMENT);
        card.setLayout(new BorderLayout(0, 8));

        GuiTableKit.ZebraRenderer centre = new GuiTableKit.ZebraRenderer();
        centre.setHorizontalAlignment(JLabel.CENTER);
        GuiTableKit.ZebraRenderer centreStock = new GuiTableKit.ZebraRenderer();
        centreStock.setHorizontalAlignment(JLabel.CENTER);
        table.getColumnModel().getColumn(0).setCellRenderer(centre);
        table.getColumnModel().getColumn(1).setCellRenderer(new GuiTableKit.ZebraRenderer());
        table.getColumnModel().getColumn(2).setCellRenderer(new GuiTableKit.ZebraRenderer());
        table.getColumnModel().getColumn(3).setCellRenderer(centreStock);
        table.getColumnModel().getColumn(4).setCellRenderer(new GuiTableKit.StatusRenderer());

        table.getColumnModel().getColumn(0).setPreferredWidth(90);
        table.getColumnModel().getColumn(1).setPreferredWidth(155);
        table.getColumnModel().getColumn(2).setPreferredWidth(155);
        table.getColumnModel().getColumn(3).setPreferredWidth(65);
        table.getColumnModel().getColumn(4).setPreferredWidth(105);

        card.add(GuiTableKit.cardScroll(table), BorderLayout.CENTER);

        emptyLabel.setFont(GuiTheme.BODY_FONT);
        emptyLabel.setForeground(GuiTheme.TEXT_MUTED);
        emptyLabel.setAlignmentX(CENTER_ALIGNMENT);
        card.add(emptyLabel, BorderLayout.SOUTH);

        add(card);
        add(Box.createVerticalStrut(14));

        // ---- actions: restock + back ----
        JPanel nav = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        nav.setOpaque(false);
        nav.setMaximumSize(new Dimension(680, 48));
        JButton back = GuiTheme.pillButton(
                "<  Back to Dashboard", GuiTheme.CARD, GuiTheme.TEXT_DARK, GuiTheme.BORDER);
        back.addActionListener(e -> app.goBackOr(GuiMain.CAREGIVER));
        JButton restock = GuiTheme.macaronButton("Restock Selected Medicine", GuiTheme.ButtonTone.MINT_GREEN);
        restock.setPreferredSize(new Dimension(230, 38));
        restock.addActionListener(e -> restockSelected());
        nav.add(back);
        nav.add(restock);
        add(nav);

        add(Box.createVerticalGlue());
    }

    /** Called by the caregiver screen / GuiMain when this page is opened. */
    public void openFor(Caregiver c) {
        openFor(c, null);
    }

    /** Opens stock filtered strictly to selectedPatientId (or all linked patients if null). */
    public void openFor(Caregiver c, String patientId) {
        this.caregiver = c;
        this.selectedPatientId = patientId;
        Patient selected = app.getController().getAuthorisedPatient(c, patientId);
        if (selected != null) {
            headerLabel.setText("Medicine Stock - " + selected.getName() + " (" + selected.getId() + ")");
        } else {
            headerLabel.setText("Medicine Stock - " + c.getName());
        }
        refreshTable();
    }

    /** Rebuilds all rows from the backend (strictly filtered to selected linked patient). */
    public void refreshTable() {
        model.setRowCount(0);
        if (caregiver == null) {
            emptyLabel.setText("Not logged in.");
            return;
        }
        PillBoxController ctrl = app.getController();
        Patient[] targets;
        if (selectedPatientId != null && !selectedPatientId.isEmpty()) {
            Patient p = ctrl.getAuthorisedPatient(caregiver, selectedPatientId);
            targets = (p == null) ? new Patient[0] : new Patient[]{p};
        } else {
            targets = ctrl.getLinkedPatients(caregiver);
        }

        int total = 0;
        for (int i = 0; i < targets.length; i++) {
            total += ctrl.getMedicationsFor(caregiver, targets[i].getId()).length;
        }
        rowPatientIds = new String[total];
        rowMedIds = new String[total];

        int rows = 0;
        for (int i = 0; i < targets.length; i++) {
            Patient p = targets[i];
            String pid = p.getId();
            String patientLabel = pid + " - " + p.getName();
            Medication[] meds = ctrl.getMedicationsFor(caregiver, pid);
            for (int m = 0; m < meds.length; m++) {
                Medication med = meds[m];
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
                ? "No medicines yet for this patient. Use \"Add Medicine\" on the caregiver dashboard."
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
            GuiDialog.showWarning(this, "Not Logged In", "Please log in as a caregiver first.");
            return;
        }
        int selected = table.getSelectedRow();
        if (selected < 0 || selected >= rowMedIds.length) {
            GuiDialog.showWarning(this, "No Medicine Selected",
                    "Please select a medicine row in the table first.");
            return;
        }
        String patientId = rowPatientIds[selected];
        String medId = rowMedIds[selected];
        Patient pat = app.getController().getAuthorisedPatient(caregiver, patientId);
        Medication med = (pat == null) ? null : pat.findMedication(medId);
        if (med == null) {
            GuiDialog.showError(this, "Restock", "The selected medicine no longer exists.");
            refreshTable();
            return;
        }

        String input = GuiDialog.showInput(this, "Restock Medicine",
                "Restock " + med.getName() + " (" + patientId + ")\n"
                + "Current stock: " + med.getStock() + " pills\n\n"
                + "Quantity to add (positive whole number):",
                "", "Restock");
        if (input == null) return;
        input = input.trim();
        int quantity;
        try {
            quantity = Integer.parseInt(input);
        } catch (NumberFormatException nfe) {
            GuiDialog.showError(this, "Invalid Quantity", "Please enter a positive whole number.");
            return;
        }

        try {
            String result = app.getController().restockMedicine(caregiver, patientId, medId, quantity);
            GuiDialog.showSuccess(this, "Restock Successful", result);
            refreshTable();
        } catch (PillBoxException e) {
            GuiDialog.showError(this, "Could Not Restock", e.getMessage());
        }
    }
}
