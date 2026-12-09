import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * AI Visual Health Observation screen (caregiver upload + AI visual analysis).
 *
 * A dropdown lists ONLY the patients this caregiver manages (pre-selected to
 * the caregiver's active patient from the dashboard), and uploads are recorded
 * for the selected patient with controller-level ownership validation.
 *
 * Upload & Save copies the image into FileManager.HEALTH_IMAGES_DIR under a
 * unique filename and creates the HealthImageRecord. Analyse runs the AI
 * observation on a SwingWorker (never on the event thread): the stored image
 * is sent to the vision model as a Base64 data URL, the reply is stored as
 * the record's observation, and the record is persisted - on failure the
 * record and image are untouched. A fixed medical disclaimer is always
 * shown with the result.
 */
public class GuiHealthImagePanel extends JPanel {

    /** Reject source files larger than 10 MB (protects memory). */
    private static final long MAX_SOURCE_BYTES = 10L * 1024 * 1024;

    /** Preview box size (the image is scaled to fit, aspect ratio kept). */
    private static final int PREVIEW_W = 240;
    private static final int PREVIEW_H = 160;

    private final GuiMain app;
    private Caregiver caregiver;    // caregiver acts on selected linked patient

    /** Parallel arrays for the caregiver patient dropdown. */
    private String[] patientIds = new String[0];

    private final JLabel headerLabel = new JLabel(" ", JLabel.CENTER);
    private final JComboBox<String> categoryBox =
            new JComboBox<>(HealthImageRecord.CATEGORIES);
    private final JComboBox<String> patientBox = new JComboBox<>();
    private final JTextField notesField = GuiTheme.textField(20);
    private final JLabel previewLabel = new JLabel("No image selected", JLabel.CENTER);
    private final JButton chooseButton = GuiTheme.macaronButton("Choose Image", GuiTheme.ButtonTone.SOFT_TEAL);
    private final JButton uploadButton = GuiTheme.macaronButton("Upload & Save", GuiTheme.ButtonTone.MINT_GREEN);
    private final JButton clearButton = GuiTheme.macaronButton("Clear", GuiTheme.ButtonTone.PALE_YELLOW);
    private final JButton analyseButton = GuiTheme.macaronButton("Analyse (AI)", GuiTheme.ButtonTone.PRIMARY_GREEN);
    private final JButton backButton = GuiTheme.macaronButton("<  Back", GuiTheme.ButtonTone.NEUTRAL);

    /** Result area: shows the AI observation (or a loading state). */
    private final JTextArea resultArea = new JTextArea(5, 40);
    private final JLabel resultTitle = GuiTheme.header("AI Observation");
    private final JLabel disclaimerLabel = new JLabel(
            "<html><div style='text-align:center;'>" + DISCLAIMER_HTML + "</div></html>");

    /** Fixed medical disclaimer shown regardless of the AI response. */
    private static final String DISCLAIMER_HTML =
            "<b>This is not a medical diagnosis.</b> AI observations describe only visible "
            + "characteristics and can be affected by lighting and image quality. "
            + "Please consult a doctor for any health concerns.";

    /** The in-progress image (loaded for preview; saved on Upload & Save). */
    private BufferedImage pendingImage;
    private String pendingExtension;   // "jpg" or "png" (saved format)

    /** The record id of the last upload (Analyses that record). */
    private String lastRecordId;

    public GuiHealthImagePanel(GuiMain app) {
        this.app = app;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        add(Box.createVerticalStrut(6));
        add(GuiTheme.pageHeader(headerLabel,
                "Upload a photo of face, tongue, hands, fingernails, or other area",
                "<  Back", e -> app.goBackOr(GuiMain.CAREGIVER)));
        add(Box.createVerticalStrut(10));

        // ---- main card: patient selector + category + preview + notes ----
        JPanel card = GuiTheme.card();
        card.setPreferredSize(new Dimension(660, 410));
        card.setMaximumSize(new Dimension(680, 430));
        card.setAlignmentX(CENTER_ALIGNMENT);
        card.setLayout(new BorderLayout(0, 8));

        // Top row: patient dropdown (caregiver mode only) + category.
        JPanel topRow = new JPanel();
        topRow.setOpaque(false);
        patientBox.setFont(GuiTheme.BODY_FONT);
        patientBox.setBackground(GuiTheme.CARD);
        patientBox.setForeground(GuiTheme.TEXT_DARK);
        categoryBox.setFont(GuiTheme.BODY_FONT);
        categoryBox.setBackground(GuiTheme.CARD);
        categoryBox.setForeground(GuiTheme.TEXT_DARK);
        topRow.add(GuiTheme.label("Patient:"));
        topRow.add(patientBox);
        topRow.add(Box.createHorizontalStrut(12));
        topRow.add(GuiTheme.label("Category:"));
        topRow.add(categoryBox);
        card.add(topRow, BorderLayout.NORTH);

        // Centre: preview + notes.
        JPanel centre = new JPanel();
        centre.setOpaque(false);
        centre.setLayout(new BoxLayout(centre, BoxLayout.Y_AXIS));
        JPanel previewPanel = new JPanel(new BorderLayout());
        previewPanel.setOpaque(false);
        previewLabel.setPreferredSize(new Dimension(PREVIEW_W, PREVIEW_H));
        previewLabel.setFont(GuiTheme.SMALL_FONT);
        previewLabel.setForeground(GuiTheme.TEXT_MUTED);
        previewLabel.setBackground(GuiTheme.CARD);
        previewLabel.setOpaque(true);
        previewLabel.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        previewPanel.add(previewLabel, BorderLayout.CENTER);
        centre.add(previewPanel);
        centre.add(Box.createVerticalStrut(6));

        JPanel notesRow = new JPanel();
        notesRow.setOpaque(false);
        notesRow.add(GuiTheme.label("Notes (optional):"));
        notesRow.add(Box.createHorizontalStrut(6));
        notesRow.add(notesField);
        centre.add(notesRow);
        card.add(centre, BorderLayout.CENTER);

        // Bottom: buttons stacked in FIXED rows. A single FlowLayout row
        // (Choose + Upload + Analyse + Clear + Back ~ 800px) is wider than
        // the card, so it wrapped; the wrapped rows were clipped by the
        // BorderLayout SOUTH height (which was computed for one row) - the
        // Analyse button was rendered outside the visible area. Fixed rows
        // can never wrap, so every button is always visible.
        chooseButton.addActionListener(e -> chooseImage());
        uploadButton.addActionListener(e -> uploadAndSave());
        analyseButton.addActionListener(e -> analyseSelected());
        clearButton.addActionListener(e -> clearForm());
        backButton.addActionListener(e -> app.goBackOr(GuiMain.CAREGIVER));
        analyseButton.setEnabled(false);   // visible but disabled until a record exists
        JPanel buttonStack = new JPanel();
        buttonStack.setOpaque(false);
        buttonStack.setLayout(new BoxLayout(buttonStack, BoxLayout.Y_AXIS));

        JPanel rowA = new JPanel();
        rowA.setOpaque(false);
        rowA.add(chooseButton);
        rowA.add(Box.createHorizontalStrut(10));
        rowA.add(uploadButton);
        buttonStack.add(rowA);
        buttonStack.add(Box.createVerticalStrut(8));

        // Analyse sits IMMEDIATELY BELOW Upload & Save, always visible
        // (disabled until Upload & Save succeeds).
        JPanel rowB = new JPanel();
        rowB.setOpaque(false);
        rowB.add(analyseButton);
        buttonStack.add(rowB);
        buttonStack.add(Box.createVerticalStrut(8));

        JPanel rowC = new JPanel();
        rowC.setOpaque(false);
        rowC.add(clearButton);
        buttonStack.add(rowC);

        card.add(buttonStack, BorderLayout.SOUTH);

        add(card);

        add(Box.createVerticalStrut(10));

        // ---- result card: AI observation + fixed disclaimer ----
        JPanel resultCard = GuiTheme.card();
        resultCard.setPreferredSize(new Dimension(660, 210));
        resultCard.setMaximumSize(new Dimension(680, 230));
        resultCard.setAlignmentX(CENTER_ALIGNMENT);
        resultCard.setLayout(new BorderLayout(0, 6));
        resultTitle.setAlignmentX(CENTER_ALIGNMENT);
        resultCard.add(resultTitle, BorderLayout.NORTH);
        resultArea.setEditable(false);
        resultArea.setFont(GuiTheme.BODY_FONT);
        resultArea.setBackground(GuiTheme.BACKGROUND);
        resultArea.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        resultArea.setLineWrap(true);
        resultArea.setWrapStyleWord(true);
        resultArea.setText("No observation yet. Upload an image, then press Analyse (AI).");
        JScrollPane resultScroll = new JScrollPane(resultArea);
        resultScroll.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        resultCard.add(resultScroll, BorderLayout.CENTER);

        disclaimerLabel.setFont(GuiTheme.SMALL_FONT);
        disclaimerLabel.setForeground(GuiTheme.TEXT_MUTED);
        disclaimerLabel.setBackground(GuiTheme.PRIMARY_LIGHT);
        disclaimerLabel.setOpaque(true);
        disclaimerLabel.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        resultCard.add(disclaimerLabel, BorderLayout.SOUTH);

        add(resultCard);

        // ---- dedicated, always-visible navigation row ----
        // The upload card's button row can end up below the fold on smaller
        // windows, which made the caregiver Back button invisible. Back gets
        // its own row here: it always returns to the correct dashboard
        // (caregiver -> CAREGIVER, patient -> PATIENT) via the existing
        // showScreen navigation, preserving the logged-in session; no data
        // is cleared by navigating away.
        JPanel navRow = new JPanel();
        navRow.setOpaque(false);
        navRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        navRow.add(backButton);
        add(navRow);

        add(Box.createVerticalGlue());
    }

    // ---------- mode setup ----------

    /** CAREGIVER mode: only the caregiver's linked patients are offered. */
    public void openFor(Caregiver c) {
        openFor(c, null);
    }

    /** CAREGIVER mode pre-selected to the caregiver's chosen linked patient. */
    public void openFor(Caregiver c, String selectedPatientId) {
        this.caregiver = c;
        headerLabel.setText("Health Image - caregiver: " + c.getName());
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
        patientBox.setEnabled(patientIds.length > 0);
        if (patientIds.length > 0) {
            patientBox.setSelectedIndex(matchIdx);
        }
        resetModeState();
        if (patientIds.length == 0) {
            GuiDialog.showWarning(this, "No Patients",
                    "You have no registered patients yet.\nRegister a patient first.");
        }
    }

    /** Common reset when the screen is (re)opened. */
    private void resetModeState() {
        lastRecordId = null;
        clearForm();
        resultArea.setText("No observation yet. Upload an image, then press Analyse (AI).");
        analyseButton.setEnabled(false);
    }

    // ---------- upload (Stage 2) ----------

    /** Opens the file chooser and loads + validates the selected image. */
    private void chooseImage() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose an image (JPG, JPEG or PNG)");
        chooser.setFileFilter(new FileNameExtensionFilter(
                "Images (JPG, JPEG, PNG)", "jpg", "jpeg", "png"));
        int result = chooser.showOpenDialog(GuiDialog.resolveOwnerWindow(this));
        if (result != JFileChooser.APPROVE_OPTION) {
            return;   // cancelled - keep current state
        }
        File source = chooser.getSelectedFile();

        // 1. Validate the file BEFORE loading it into memory.
        String name = source.getName().toLowerCase();
        if (!name.endsWith(".jpg") && !name.endsWith(".jpeg") && !name.endsWith(".png")) {
            errorDialog("Please choose a JPG, JPEG or PNG image.");
            return;
        }
        if (source.length() > MAX_SOURCE_BYTES) {
            errorDialog("Image is too large (over 10 MB).\nPlease choose a smaller photo.");
            return;
        }

        // 2. Load and decode; a corrupted file throws and is reported.
        BufferedImage img;
        try {
            img = ImageIO.read(source);
        } catch (IOException e) {
            errorDialog("Could not read the image file.");
            return;
        }
        if (img == null) {
            // ImageIO returns null for unreadable/corrupted content.
            errorDialog("The file is not a valid image (corrupted or unsupported).");
            return;
        }
        if (img.getWidth() < 50 || img.getHeight() < 50) {
            errorDialog("The image is too small to be useful (min 50 x 50 pixels).");
            return;
        }

        // 3. Accept: keep it for preview/save.
        this.pendingImage = img;
        this.pendingExtension = name.endsWith(".png") ? "png" : "jpg";
        updatePreview();
    }

    /** Upload & Save: copy the image into the storage folder with a unique
     *  filename, then create + persist the record. No record is created if
     *  the image could not be saved. */
    private void uploadAndSave() {
        if (pendingImage == null) {
            errorDialog("Please choose an image first.");
            return;
        }
        // Who is the image for?
        int selected = patientBox.getSelectedIndex();
        if (selected < 0 || selected >= patientIds.length) {
            errorDialog("Please select a patient.");
            return;
        }
        String pid = patientIds[selected];
        Patient p = app.getController().findPatient(pid);
        String pname = (p == null) ? pid : p.getName();

        // Unique record id + unique filename (reuses the controller's
        // gap-safe id generators; the filename embeds the record id, so it
        // can never collide either).
        String recordId = app.getController().nextHealthImageId();
        if (recordId == null) {
            errorDialog("No free record ids left.");
            return;
        }
        String category = (String) categoryBox.getSelectedItem();
        LocalDateTime now = LocalDateTime.now();
        String timestamp = now.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String fileName = category.toLowerCase() + "_" + recordId.toLowerCase()
                + "_" + timestamp + "." + pendingExtension;
        String storedPath = FileManager.HEALTH_IMAGES_DIR + "/" + fileName;

        // 1. Save the IMAGE FIRST; on failure, no record is created.
        File target = new File(storedPath);
        File dir = new File(FileManager.HEALTH_IMAGES_DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            errorDialog("Could not create the image storage folder.");
            return;
        }
        boolean written;
        try {
            // Re-encoding guarantees a valid image of the exact expected format;
            // strip alpha channel if writing JPEG so ImageIO never rejects ARGB images.
            BufferedImage toWrite = pendingImage;
            if (!"png".equals(pendingExtension) && toWrite.getColorModel().hasAlpha()) {
                BufferedImage rgb = new BufferedImage(
                        toWrite.getWidth(), toWrite.getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D g2 = rgb.createGraphics();
                g2.setColor(Color.WHITE);
                g2.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
                g2.drawImage(toWrite, 0, 0, null);
                g2.dispose();
                toWrite = rgb;
            }
            written = ImageIO.write(toWrite,
                    pendingExtension.equals("png") ? "png" : "jpeg", target);
        } catch (IOException e) {
            written = false;
        }
        if (!written || !target.exists() || target.length() == 0) {
            errorDialog("Could not save the image to the storage folder.\nNo record was created.");
            target.delete();   // remove a possible partial file
            return;
        }

        // 2. Image saved -> create and persist the record through the
        //    existing controller + FileManager mechanisms.
        String uploadDate = now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        HealthImageRecord record = new HealthImageRecord(recordId, pid, category,
                storedPath, uploadDate, "", notesField.getText().trim());
        // Controller-enforced caregiver permission + patient ownership.
        String rejection = app.getController().saveHealthImageRecord(caregiver, record);
        if (rejection != null) {
            // Rejected: undo the image write so nothing is orphaned.
            target.delete();
            errorDialog(rejection);
            return;
        }
        app.getController().saveAll();   // immediate persistence

        lastRecordId = recordId;
        analyseButton.setEnabled(true);
        notesField.setText("");
        GuiDialog.showSuccess(this, "Upload Successful",
                "Image uploaded and record saved.\n\nRecord ID: " + recordId
                + "\nPatient: " + pid + " - " + pname
                + "\nCategory: " + category
                + "\nSaved as: " + fileName
                + "\n\nPress Analyse (AI) to add an AI observation.");
    }

    // ---------- AI analysis (Stage 3) ----------

    /** Runs the AI observation for the last uploaded record on a background
     *  worker; the GUI stays responsive and the button re-enables on
     *  completion (success OR failure). On failure the record is untouched. */
    private void analyseSelected() {
        if (lastRecordId == null) {
            errorDialog("Upload and save an image first.");
            return;
        }
        final String recordId = lastRecordId;

        // Loading state.
        analyseButton.setEnabled(false);
        uploadButton.setEnabled(false);
        chooseButton.setEnabled(false);
        clearButton.setEnabled(false);
        resultArea.setText("Analysing the image...\n(This contacts the AI service and can take"
                + " several seconds. Please wait.)");
        // The result card can sit below the visible viewport; scroll it into
        // view so the loading state (and later the result) is actually seen.
        resultArea.scrollRectToVisible(resultArea.getBounds());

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
                // Always re-enable the controls, whatever happened.
                analyseButton.setEnabled(true);
                uploadButton.setEnabled(true);
                chooseButton.setEnabled(true);
                clearButton.setEnabled(true);
                try {
                    String result = get();
                    if (result != null && result.startsWith("ERROR_AI: ")) {
                        resultArea.setText("The AI observation could not be completed.\n\n"
                                + result.substring("ERROR_AI: ".length())
                                + "\n\nYour uploaded image and record are safe -"
                                + " you can try Analyse again later.");
                        GuiDialog.showWarning(GuiHealthImagePanel.this, "AI Unavailable",
                                "AI observation failed: " + result.substring("ERROR_AI: ".length()));
                    } else if (result != null && result.startsWith("ERROR_INPUT: ")) {
                        resultArea.setText("The observation could not run.\n\n"
                                + result.substring("ERROR_INPUT: ".length()));
                        GuiDialog.showWarning(GuiHealthImagePanel.this, "Observation Not Started",
                                result.substring("ERROR_INPUT: ".length()));
                    } else {
                        resultArea.setText(result == null ? "" : result);
                        resultArea.setCaretPosition(0);
                        // Make sure the finished result is visible too.
                        resultArea.scrollRectToVisible(resultArea.getBounds());
                    }
                } catch (Exception ex) {
                    resultArea.setText("The observation could not be completed.");
                }
            }
        }.execute();
    }

    /** Clears the pending image, preview and notes. */
    private void clearForm() {
        pendingImage = null;
        pendingExtension = null;
        notesField.setText("");
        previewLabel.setText("No image selected");
        previewLabel.setIcon(null);
    }

    // ---------- preview rendering ----------

    /** Shows the pending image scaled to fit the preview box, aspect ratio preserved. */
    private void updatePreview() {
        if (pendingImage == null) {
            return;
        }
        previewLabel.setIcon(new javax.swing.ImageIcon(
                GuiTheme.scaleImageToFit(pendingImage, PREVIEW_W, PREVIEW_H)));
        previewLabel.setText(null);
    }

    private void errorDialog(String message) {
        GuiDialog.showError(this, "Health Image", message);
    }
}
