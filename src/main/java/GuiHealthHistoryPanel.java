import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;

/**
 * Health Image Observation HISTORY screen (GUI, Stage 4).
 *
 * Shows previously uploaded health images and their saved AI observations,
 * using the existing records/images from Stages 1-3 - no second storage.
 *
 * Two modes:
 *  - PATIENT mode (from the patient dashboard): the logged-in patient sees
 *    ONLY their own records.
 *  - CAREGIVER mode (from the caregiver dashboard): a dropdown offers only
 *    the caregiver's linked patients, and every retrieval is revalidated in
 *    the CONTROLLER (getHealthImagesFor checks c.looksAfter(patientId)) -
 *    the dropdown alone never grants access.
 *
 * Selecting an entry shows a larger image preview, the saved observation
 * (or "Not analysed yet"), the optional notes, and the fixed medical
 * disclaimer. Unanalysed records can be re-analysed from here via the
 * existing controller.observeHealthImage() on a SwingWorker - no duplicate
 * record is created and failures leave the record untouched.
 */
public class GuiHealthHistoryPanel extends JPanel {

    private static final int PREVIEW_W = 280;
    private static final int PREVIEW_H = 190;

    private final GuiMain app;
    private Patient patient;        // patient mode
    private Caregiver caregiver;    // caregiver mode
    private boolean caregiverMode = false;

    /** Parallel arrays for the caregiver patient dropdown. */
    private String[] patientIds = new String[0];

    private final JLabel headerLabel = new JLabel(" ", JLabel.CENTER);
    private final JComboBox<String> patientBox = new JComboBox<>();
    private final JLabel previewLabel = new JLabel("Select an entry", JLabel.CENTER);
    private final JTextArea observationArea = new JTextArea(5, 34);
    private final JLabel notesLabel = new JLabel(" ", JLabel.CENTER);
    private final JButton analyseButton = GuiTheme.menuButton("Analyse (AI)", e -> analyseSelected());
    private final JButton backButton = GuiTheme.secondaryButton("Back");

    /** History entries (newest first) + the JList model. */
    private HealthImageRecord[] records = new HealthImageRecord[0];
    private final DefaultListModel<String> listModel = new DefaultListModel<>();
    private final JList<String> historyList = new JList<>(listModel);

    public GuiHealthHistoryPanel(GuiMain app) {
        this.app = app;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        headerLabel.setFont(GuiTheme.TITLE_FONT);
        headerLabel.setForeground(GuiTheme.TEXT_DARK);
        headerLabel.setAlignmentX(CENTER_ALIGNMENT);
        add(Box.createVerticalStrut(12));
        add(headerLabel);
        add(Box.createVerticalStrut(10));

        // ---- main card: selector + history list + detail view ----
        JPanel card = GuiTheme.card(480, 400);
        card.setLayout(new BorderLayout(0, 8));

        // Top: patient dropdown (caregiver mode) / label (patient mode).
        JPanel topRow = new JPanel();
        topRow.setOpaque(false);
        patientBox.setFont(GuiTheme.BODY_FONT);
        patientBox.setBackground(GuiTheme.CARD);
        patientBox.setForeground(GuiTheme.TEXT_DARK);
        patientBox.addActionListener(e -> refreshHistory());
        topRow.add(GuiTheme.label("Patient:"));
        topRow.add(patientBox);
        card.add(topRow, BorderLayout.NORTH);

        // Centre: history list (left) + detail (right).
        JPanel centre = new JPanel(new BorderLayout(10, 0));
        centre.setOpaque(false);

        historyList.setFont(GuiTheme.BODY_FONT);
        historyList.setSelectionBackground(GuiTheme.PRIMARY_LIGHT);
        historyList.setSelectionForeground(GuiTheme.TEXT_DARK);
        historyList.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        historyList.addListSelectionListener(e -> showSelectedEntry());
        JScrollPane listScroll = new JScrollPane(historyList);
        listScroll.setPreferredSize(new Dimension(210, 250));
        centre.add(listScroll, BorderLayout.WEST);

        // Detail: image preview + observation + notes + disclaimer.
        JPanel detail = new JPanel();
        detail.setOpaque(false);
        detail.setLayout(new BoxLayout(detail, BoxLayout.Y_AXIS));

        previewLabel.setPreferredSize(new Dimension(PREVIEW_W, PREVIEW_H));
        previewLabel.setFont(GuiTheme.SMALL_FONT);
        previewLabel.setForeground(GuiTheme.TEXT_MUTED);
        previewLabel.setBackground(GuiTheme.CARD);
        previewLabel.setOpaque(true);
        previewLabel.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        previewLabel.setAlignmentX(CENTER_ALIGNMENT);
        detail.add(previewLabel);
        detail.add(Box.createVerticalStrut(6));

        observationArea.setEditable(false);
        observationArea.setFont(GuiTheme.BODY_FONT);
        observationArea.setBackground(GuiTheme.BACKGROUND);
        observationArea.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        observationArea.setLineWrap(true);
        observationArea.setWrapStyleWord(true);
        observationArea.setText("Select an entry to view its observation.");
        JScrollPane obsScroll = new JScrollPane(observationArea);
        obsScroll.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        obsScroll.setPreferredSize(new Dimension(PREVIEW_W + 20, 110));
        detail.add(obsScroll);
        detail.add(Box.createVerticalStrut(4));

        notesLabel.setFont(GuiTheme.SMALL_FONT);
        notesLabel.setForeground(GuiTheme.TEXT_MUTED);
        notesLabel.setAlignmentX(CENTER_ALIGNMENT);
        detail.add(notesLabel);
        detail.add(Box.createVerticalStrut(6));

        JLabel disclaimer = new JLabel("<html><div style='text-align:center;'>"
                + "<b>This is not a medical diagnosis.</b> AI observations describe only "
                + "visible characteristics and can be affected by lighting and image "
                + "quality. Please consult a doctor for any health concerns.</div></html>");
        disclaimer.setFont(GuiTheme.SMALL_FONT);
        disclaimer.setForeground(GuiTheme.TEXT_MUTED);
        disclaimer.setBackground(GuiTheme.PRIMARY_LIGHT);
        disclaimer.setOpaque(true);
        disclaimer.setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
        disclaimer.setAlignmentX(CENTER_ALIGNMENT);
        detail.add(disclaimer);

        centre.add(detail, BorderLayout.CENTER);
        card.add(centre, BorderLayout.CENTER);

        // Bottom: analyse + back.
        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        // Analyse is a CAREGIVER-only operation: hide the button entirely in
        // patient mode (patient history is read-only).
        analyseButton.setVisible(caregiverMode);
        analyseButton.setEnabled(false);
        backButton.addActionListener(e -> app.showScreen(caregiverMode
                ? GuiMain.CAREGIVER : GuiMain.PATIENT));
        buttons.add(analyseButton);
        buttons.add(Box.createHorizontalStrut(12));
        buttons.add(backButton);
        card.add(buttons, BorderLayout.SOUTH);

        add(card);
        add(Box.createVerticalGlue());
    }

    // ---------- mode setup ----------

    /** PATIENT mode: shows only this patient's own records. */
    public void openFor(Patient p) {
        this.patient = p;
        this.caregiver = null;
        this.caregiverMode = false;
        headerLabel.setText("Health Image History - " + p.getName() + " (" + p.getId() + ")");
        patientBox.removeAllItems();
        patientBox.addItem(p.getId() + " - " + p.getName());
        patientBox.setEnabled(false);
        refreshHistory();
    }

    /** CAREGIVER mode: dropdown offers only linked patients; every
     *  retrieval is revalidated by the controller (looksAfter). */
    public void openFor(Caregiver c) {
        this.caregiver = c;
        this.patient = null;
        this.caregiverMode = true;
        headerLabel.setText("Health Image History - caregiver: " + c.getName());
        patientBox.removeAllItems();
        patientIds = new String[c.getPatientCount()];
        for (int i = 0; i < c.getPatientCount(); i++) {
            String pid = c.getPatientId(i);
            Patient p = app.getController().findPatient(pid);
            String pname = (p == null) ? pid : p.getName();
            patientIds[i] = pid;
            patientBox.addItem(pid + " - " + pname);
        }
        patientBox.setEnabled(patientIds.length > 0);
        refreshHistory();
        if (patientIds.length == 0) {
            JOptionPane.showMessageDialog(this,
                    "You have no registered patients yet.\nRegister a patient first.",
                    "No patients", JOptionPane.WARNING_MESSAGE);
        }
    }

    // ---------- history list ----------

    /** The patient id currently selected for viewing. */
    private String currentPatientId() {
        if (caregiverMode) {
            int selected = patientBox.getSelectedIndex();
            if (selected < 0 || selected >= patientIds.length) {
                return null;
            }
            return patientIds[selected];
        }
        return patient == null ? null : patient.getId();
    }

    /** Reloads the history list for the selected patient (ownership is
     *  revalidated inside the controller). */
    private void refreshHistory() {
        listModel.clear();
        records = new HealthImageRecord[0];
        previewLabel.setIcon(null);
        previewLabel.setText("Select an entry");
        observationArea.setText("Select an entry to view its observation.");
        notesLabel.setText(" ");
        analyseButton.setEnabled(false);

        String pid = currentPatientId();
        if (pid == null) {
            return;
        }
        // Controller-level ownership check: an unlinked caregiver id gets
        // an empty array back, never the records.
        records = app.getController().getHealthImagesFor(
                caregiverMode ? caregiver : null, pid);
        if (records.length == 0) {
            listModel.addElement("(no records yet)");
            historyList.setEnabled(false);
            return;
        }
        historyList.setEnabled(true);
        for (int i = 0; i < records.length; i++) {
            HealthImageRecord r = records[i];
            boolean analysed = r.getObservation() != null && !r.getObservation().isEmpty();
            listModel.addElement(r.getUploadDate() + "  " + r.getCategory()
                    + (analysed ? "" : "  [Not analysed yet]"));
        }
    }

    /** Shows the detail view for the selected history entry. */
    private void showSelectedEntry() {
        int selected = historyList.getSelectedIndex();
        if (selected < 0 || selected >= records.length) {
            return;   // "(no records yet)" placeholder or nothing selected
        }
        HealthImageRecord r = records[selected];

        // Image preview: missing/corrupt files show a message, never a crash.
        BufferedImage img = null;
        File file = new File(r.getImagePath());
        if (file.exists() && file.isFile()) {
            try {
                img = ImageIO.read(file);
            } catch (IOException e) {
                img = null;
            }
        }
        if (img != null) {
            previewLabel.setIcon(new javax.swing.ImageIcon(
                    scaleToFit(img, PREVIEW_W, PREVIEW_H)));
            previewLabel.setText(null);
        } else {
            previewLabel.setIcon(null);
            previewLabel.setText("Image file not available");
        }

        // Observation or the not-analysed status.
        boolean analysed = r.getObservation() != null && !r.getObservation().isEmpty();
        observationArea.setText(analysed
                ? r.getObservation()
                : "Not analysed yet.\n\nPress Analyse (AI) to request an AI observation"
                + " for this record.");
        observationArea.setCaretPosition(0);

        // Notes.
        String notes = r.getNotes();
        notesLabel.setText((notes == null || notes.isEmpty() || notes.equals("-"))
                ? " " : "Notes: " + notes);

        // Analyse available only for not-yet-analysed records, and only in
        // caregiver mode (patient history is read-only).
        analyseButton.setEnabled(caregiverMode && !analysed);
    }

    // ---------- re-analysis (reuses controller.observeHealthImage) ----------

    /** Runs the AI observation for the selected unanalysed record on a
     *  background worker; the record is only updated on success. */
    private void analyseSelected() {
        // Caregiver-only: patients never see this button, and the controller
        // rejects a null caregiver anyway (defence in depth).
        if (!caregiverMode || caregiver == null) {
            return;
        }
        int selected = historyList.getSelectedIndex();
        if (selected < 0 || selected >= records.length) {
            return;
        }
        final HealthImageRecord record = records[selected];
        if (record.getObservation() != null && !record.getObservation().isEmpty()) {
            return;   // already analysed
        }
        final String recordId = record.getRecordId();

        analyseButton.setEnabled(false);
        backButton.setEnabled(false);
        patientBox.setEnabled(false);
        historyList.setEnabled(false);
        observationArea.setText("Analysing the image...\n(This contacts the AI service and"
                + " can take several seconds. Please wait.)");

        final PillBoxController controller = app.getController();
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                try {
                    return controller.observeHealthImage(caregiver, recordId);
                } catch (AIServiceException e) {
                    return "ERROR_AI: " + e.getMessage();
                } catch (InvalidInputException e) {
                    return "ERROR_INPUT: " + e.getMessage();
                }
            }

            @Override
            protected void done() {
                patientBox.setEnabled(caregiverMode && patientIds.length > 0);
                historyList.setEnabled(true);
                backButton.setEnabled(true);
                try {
                    String result = get();
                    if (result != null && result.startsWith("ERROR_AI: ")) {
                        observationArea.setText("The AI observation could not be completed.\n\n"
                                + result.substring("ERROR_AI: ".length())
                                + "\n\nThe record and image are safe - try again later.");
                        JOptionPane.showMessageDialog(GuiHealthHistoryPanel.this,
                                "AI observation failed: " + result.substring("ERROR_AI: ".length()),
                                "AI unavailable", JOptionPane.WARNING_MESSAGE);
                        analyseButton.setEnabled(true);
                    } else if (result != null && result.startsWith("ERROR_INPUT: ")) {
                        observationArea.setText("The observation could not run.\n\n"
                                + result.substring("ERROR_INPUT: ".length()));
                        analyseButton.setEnabled(true);
                    } else {
                        observationArea.setText(result == null ? "" : result);
                        observationArea.setCaretPosition(0);
                        // Mark the entry as analysed in the list label.
                        listModel.set(historyList.getSelectedIndex(),
                                record.getUploadDate() + "  " + record.getCategory());
                        analyseButton.setEnabled(false);
                    }
                } catch (Exception ex) {
                    observationArea.setText("The observation could not be completed.");
                    analyseButton.setEnabled(true);
                }
            }
        }.execute();
    }

    // ---------- helpers ----------

    /** Scales an image to fit width x height, aspect ratio preserved. */
    private static BufferedImage scaleToFit(BufferedImage img, int maxW, int maxH) {
        int iw = img.getWidth();
        int ih = img.getHeight();
        int w;
        int h;
        if ((double) iw / maxW > (double) ih / maxH) {
            w = maxW;
            h = Math.max(1, (int) Math.round((double) ih * maxW / iw));
        } else {
            h = maxH;
            w = Math.max(1, (int) Math.round((double) iw * maxH / ih));
        }
        BufferedImage scaled = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(img, 0, 0, w, h, null);
        g.dispose();
        return scaled;
    }
}
