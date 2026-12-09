import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

/**
 * Assessment History & Progress Comparison screen for the AI TCM Health Assistant.
 *
 * Two strict access modes (ownership revalidated in PillBoxController on every call):
 * - PATIENT mode: view own assessments, filter by type, inspect structured results,
 *   compare two assessments (including side-by-side wound photo progress comparison),
 *   and delete own assessment records (also removing stored photos from disk).
 * - CAREGIVER mode: read-only review of linked patients' TCM assessment summaries
 *   and comparisons; cannot delete patient records, and every view clearly states
 *   that results are preliminary wellness observations, never confirmed diagnoses.
 *
 * Uses no Java Collections (plain arrays + counters only).
 */
public class GuiTCMHistoryPanel extends JPanel {

    private static final String[] FILTER_OPTIONS = {
            "All Assessments",
            "Tongue Analysis",
            "Facial Complexion Analysis",
            "Wound Assessment",
            "Health Consultation"
    };

    private final GuiMain app;
    private Patient patient;
    private Caregiver caregiver;
    private boolean caregiverMode = false;

    private String[] linkedPatientIds = new String[0];
    private TCMAssessment[] visibleAssessments = new TCMAssessment[0];
    private boolean updatingDropdown = false;

    private final JLabel headerLabel = new JLabel("AI TCM Assessment History", JLabel.CENTER);
    private final JLabel roleBanner = new JLabel(" ", JLabel.CENTER);
    private final JComboBox<String> patientBox = new JComboBox<>();
    private final JComboBox<String> filterBox = new JComboBox<>(FILTER_OPTIONS);

    private final DefaultListModel<String> listModel = new DefaultListModel<>();
    private final JList<String> assessmentList = new JList<>(listModel);

    private final JLabel imagePreviewLabel = new JLabel("No photo attached", JLabel.CENTER);
    private final JTextArea detailArea = new JTextArea(14, 38);

    private final JButton compareButton = GuiTheme.macaronButton("Compare / Wound Progress", GuiTheme.ButtonTone.PASTEL_BLUE);
    private final JButton deleteButton = GuiTheme.macaronButton("Delete Record", GuiTheme.ButtonTone.DUSTY_PINK);
    private final JButton backTcmButton = GuiTheme.macaronButton("TCM Assistant", GuiTheme.ButtonTone.LIGHT_SAGE);
    private final JButton backDashButton = GuiTheme.macaronButton("<  Back to Dashboard", GuiTheme.ButtonTone.NEUTRAL);

    public GuiTCMHistoryPanel(GuiMain app) {
        this.app = app;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        add(Box.createVerticalStrut(6));
        add(GuiTheme.pageHeader(headerLabel,
                "Review saved assessments, compare progress over time, or manage records",
                "<  Back", e -> app.goBackOr(caregiverMode ? GuiMain.CAREGIVER : GuiMain.PATIENT)));
        add(Box.createVerticalStrut(8));

        roleBanner.setFont(GuiTheme.SMALL_FONT);
        roleBanner.setForeground(GuiTheme.PRIMARY_DARK);
        roleBanner.setBackground(GuiTheme.PRIMARY_LIGHT);
        roleBanner.setOpaque(true);
        roleBanner.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        roleBanner.setAlignmentX(CENTER_ALIGNMENT);
        add(roleBanner);
        add(Box.createVerticalStrut(10));

        // ---- Main card ----
        JPanel mainCard = GuiTheme.card();
        mainCard.setPreferredSize(new Dimension(660, 460));
        mainCard.setMaximumSize(new Dimension(680, 490));
        mainCard.setAlignmentX(CENTER_ALIGNMENT);
        mainCard.setLayout(new BorderLayout(0, 10));

        // Top controls: patient selector + type filter
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        controls.setOpaque(false);
        patientBox.setFont(GuiTheme.BODY_FONT);
        patientBox.setBackground(GuiTheme.CARD);
        patientBox.addActionListener(e -> {
            if (!updatingDropdown) {
                refreshList();
            }
        });
        filterBox.setFont(GuiTheme.BODY_FONT);
        filterBox.setBackground(GuiTheme.CARD);
        filterBox.addActionListener(e -> {
            if (!updatingDropdown) {
                refreshList();
            }
        });

        controls.add(GuiTheme.label("Patient:"));
        controls.add(patientBox);
        controls.add(Box.createHorizontalStrut(8));
        controls.add(GuiTheme.label("Filter:"));
        controls.add(filterBox);
        mainCard.add(controls, BorderLayout.NORTH);

        // Centre: assessment list (left) + detail pane (right)
        JPanel centre = new JPanel(new BorderLayout(12, 0));
        centre.setOpaque(false);

        assessmentList.setFont(GuiTheme.BODY_FONT);
        assessmentList.setSelectionBackground(GuiTheme.PRIMARY_LIGHT);
        assessmentList.setSelectionForeground(GuiTheme.TEXT_DARK);
        assessmentList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSelectedAssessment();
            }
        });
        JScrollPane listScroll = new JScrollPane(assessmentList);
        listScroll.setPreferredSize(new Dimension(235, 340));
        listScroll.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        centre.add(listScroll, BorderLayout.WEST);

        JPanel detailPanel = new JPanel(new BorderLayout(0, 8));
        detailPanel.setOpaque(false);

        imagePreviewLabel.setPreferredSize(new Dimension(260, 150));
        imagePreviewLabel.setFont(GuiTheme.SMALL_FONT);
        imagePreviewLabel.setForeground(GuiTheme.TEXT_MUTED);
        imagePreviewLabel.setBackground(GuiTheme.BACKGROUND);
        imagePreviewLabel.setOpaque(true);
        imagePreviewLabel.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        detailPanel.add(imagePreviewLabel, BorderLayout.NORTH);

        detailArea.setEditable(false);
        detailArea.setLineWrap(true);
        detailArea.setWrapStyleWord(true);
        detailArea.setFont(GuiTheme.BODY_FONT);
        detailArea.setBackground(GuiTheme.BACKGROUND);
        detailArea.setForeground(GuiTheme.TEXT_DARK);
        detailArea.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        detailArea.setText("Select an assessment on the left to view full observations and recommendations.");
        JScrollPane detailScroll = new JScrollPane(detailArea);
        detailScroll.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        detailScroll.setPreferredSize(new Dimension(360, 220));
        detailPanel.add(detailScroll, BorderLayout.CENTER);

        centre.add(detailPanel, BorderLayout.CENTER);
        mainCard.add(centre, BorderLayout.CENTER);

        // Action row inside card
        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 4));
        actionRow.setOpaque(false);
        compareButton.setPreferredSize(new Dimension(220, 36));
        deleteButton.setPreferredSize(new Dimension(150, 36));
        compareButton.addActionListener(e -> openComparisonDialog());
        deleteButton.addActionListener(e -> deleteSelectedAssessment());
        actionRow.add(compareButton);
        actionRow.add(deleteButton);
        mainCard.add(actionRow, BorderLayout.SOUTH);

        add(mainCard);
        add(Box.createVerticalStrut(10));

        // Navigation row
        JPanel navRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 4));
        navRow.setOpaque(false);
        backTcmButton.addActionListener(e -> {
            if (patient != null) {
                app.openTCMAssistantFor(patient);
            }
        });
        backDashButton.addActionListener(e -> app.goBackOr(
                caregiverMode ? GuiMain.CAREGIVER : GuiMain.PATIENT));
        navRow.add(backTcmButton);
        navRow.add(backDashButton);
        add(navRow);
        add(Box.createVerticalGlue());
    }

    // ---------- mode setup ----------

    /** Opens history in PATIENT mode (full view, compare, and delete own records). */
    public void openFor(Patient p) {
        this.patient = p;
        this.caregiver = null;
        this.caregiverMode = false;
        headerLabel.setText("My AI TCM Assessment History - " + p.getName());
        roleBanner.setText("Private Patient Records (" + p.getId()
                + ") - Only you and your authorised caregiver can view these wellness summaries.");
        updatingDropdown = true;
        try {
            patientBox.removeAllItems();
            patientBox.addItem(p.getId() + " - " + p.getName());
            patientBox.setEnabled(false);
            filterBox.setSelectedIndex(0);
        } finally {
            updatingDropdown = false;
        }
        deleteButton.setVisible(true);
        backTcmButton.setVisible(true);
        backDashButton.setText("Patient Dashboard");
        refreshList();
    }

    /** Opens history in CAREGIVER mode (read-only for linked patients only). */
    public void openFor(Caregiver c) {
        openFor(c, null);
    }

    /** Opens history in CAREGIVER mode pre-selected to the caregiver's chosen linked patient. */
    public void openFor(Caregiver c, String selectedPatientId) {
        this.caregiver = c;
        this.patient = null;
        this.caregiverMode = true;
        headerLabel.setText("TCM Wellness History - Caregiver: " + c.getName());
        roleBanner.setText("Caregiver Read-Only Summary View - Preliminary wellness notes only, "
                + "NOT confirmed medical diagnoses or medication changes.");
        updatingDropdown = true;
        try {
            patientBox.removeAllItems();
            Patient[] linked = app.getController().getLinkedPatients(c);
            linkedPatientIds = new String[linked.length];
            int matchIdx = 0;
            for (int i = 0; i < linked.length; i++) {
                linkedPatientIds[i] = linked[i].getId();
                patientBox.addItem(linked[i].getId() + " - " + linked[i].getName());
                if (linked[i].getId().equals(selectedPatientId)) {
                    matchIdx = i;
                }
            }
            patientBox.setEnabled(linkedPatientIds.length > 0);
            if (linkedPatientIds.length > 0) {
                patientBox.setSelectedIndex(matchIdx);
            }
            filterBox.setSelectedIndex(0);
        } finally {
            updatingDropdown = false;
        }
        deleteButton.setVisible(false);
        backTcmButton.setVisible(false);
        backDashButton.setText("Caregiver Dashboard");
        refreshList();
    }

    // ---------- data loading ----------

    private String currentPatientId() {
        if (caregiverMode) {
            int idx = patientBox.getSelectedIndex();
            if (idx < 0 || idx >= linkedPatientIds.length) {
                return null;
            }
            return linkedPatientIds[idx];
        }
        return (patient == null) ? null : patient.getId();
    }

    private TCMAssessmentType currentFilterType() {
        int idx = filterBox.getSelectedIndex();
        if (idx == 1) return TCMAssessmentType.TONGUE;
        if (idx == 2) return TCMAssessmentType.FACE;
        if (idx == 3) return TCMAssessmentType.WOUND;
        if (idx == 4) return TCMAssessmentType.CONSULTATION;
        return null;
    }

    private void refreshList() {
        listModel.clear();
        visibleAssessments = new TCMAssessment[0];
        imagePreviewLabel.setIcon(null);
        imagePreviewLabel.setText("No photo attached");
        detailArea.setText("Select an assessment on the left to view full observations and recommendations.");
        deleteButton.setEnabled(false);

        String pid = currentPatientId();
        if (pid == null) {
            compareButton.setEnabled(false);
            return;
        }
        User requester = caregiverMode ? (User) caregiver : (User) patient;
        TCMAssessmentType filter = currentFilterType();
        if (filter == null) {
            visibleAssessments = app.getController().getTCMAssessmentsFor(requester, pid);
        } else {
            visibleAssessments = app.getController().getTCMAssessmentsByType(requester, pid, filter);
        }

        if (visibleAssessments.length == 0) {
            listModel.addElement("(No saved assessments yet)");
            assessmentList.setEnabled(false);
            compareButton.setEnabled(false);
            return;
        }
        assessmentList.setEnabled(true);
        for (int i = 0; i < visibleAssessments.length; i++) {
            TCMAssessment a = visibleAssessments[i];
            listModel.addElement(a.getDateTime() + "  " + a.getAssessmentType().getEnglishTitle()
                    + (a.isDemoMode() ? " [Demo]" : ""));
        }
        compareButton.setEnabled(visibleAssessments.length >= 2);
        assessmentList.setSelectedIndex(0);
    }

    private void showSelectedAssessment() {
        int idx = assessmentList.getSelectedIndex();
        if (idx < 0 || idx >= visibleAssessments.length) {
            deleteButton.setEnabled(false);
            return;
        }
        TCMAssessment a = visibleAssessments[idx];
        deleteButton.setEnabled(!caregiverMode);

        // Load thumbnail safely if a photo was retained
        BufferedImage img = loadSafeImage(a.getImagePath());
        if (img != null) {
            imagePreviewLabel.setIcon(new ImageIcon(GuiTheme.scaleImageToFit(img, 250, 145)));
            imagePreviewLabel.setText(null);
        } else if (a.getAssessmentType().isImageBased()) {
            imagePreviewLabel.setIcon(null);
            imagePreviewLabel.setText("Photo not stored (or removed for privacy)");
        } else {
            imagePreviewLabel.setIcon(null);
            imagePreviewLabel.setText("Text-based Health Consultation");
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Assessment ID: ").append(a.getAssessmentId())
                .append("   |   Date: ").append(a.getDateTime()).append("\n");
        if (!"-".equals(a.getPatientInput()) && !a.getPatientInput().isEmpty()) {
            sb.append("\nReported Symptoms / Input:\n").append(a.getPatientInput()).append("\n");
        }
        sb.append("\n").append(a.getResult().toFormattedText());
        detailArea.setText(sb.toString());
        detailArea.setCaretPosition(0);
    }

    private void deleteSelectedAssessment() {
        if (caregiverMode || patient == null) {
            return;
        }
        int idx = assessmentList.getSelectedIndex();
        if (idx < 0 || idx >= visibleAssessments.length) {
            return;
        }
        TCMAssessment a = visibleAssessments[idx];
        boolean confirm = GuiDialog.showConfirm(
                this,
                "Confirm Delete Assessment",
                "Delete assessment " + a.getAssessmentId() + " (" + a.getAssessmentType().getEnglishTitle()
                        + ", " + a.getDateTime() + ")?\n"
                        + "Any saved photograph linked to this record will also be permanently deleted.",
                "Delete", "Cancel", true);
        if (!confirm) {
            return;
        }
        try {
            app.getController().deleteTCMAssessment(patient, a.getAssessmentId());
            GuiDialog.showSuccess(this, "Deleted",
                    "Assessment " + a.getAssessmentId() + " and its stored photo (if any) were deleted.");
            refreshList();
        } catch (PillBoxException ex) {
            GuiDialog.showError(this, "Delete Failed", ex.getMessage());
        }
    }

    // ---------- Comparison & Wound Progress Comparison Dialog ----------

    private void openComparisonDialog() {
        String pid = currentPatientId();
        if (pid == null) {
            return;
        }
        User requester = caregiverMode ? (User) caregiver : (User) patient;
        final TCMAssessment[] allForPatient = app.getController().getTCMAssessmentsFor(requester, pid);
        if (allForPatient.length < 2) {
            GuiDialog.showInfo(this, "Compare Assessments",
                    "At least two saved assessments are needed to compare progress.");
            return;
        }

        JDialog dialog = new JDialog(GuiDialog.resolveOwnerWindow(this),
                "Compare Assessments & Wound Progress");
        dialog.setModal(true);
        dialog.setSize(760, 580);
        GuiDialog.centerOnOwner(dialog, this);
        dialog.setLayout(new BorderLayout(10, 10));

        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(GuiTheme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        // Safety banner at top (Part 6 Wound Progress Comparison requirement)
        JLabel safetyNote = new JLabel(
                "<html><div style='text-align:center;'><b>Important Progress Comparison Notice:</b> "
                + "Comparing dates or wound photos helps you keep personal records, but visual comparisons "
                + "cannot confirm whether a wound or condition is healing or worsening. "
                + "<b>Image comparisons are NOT a substitute for professional medical follow-up.</b></div></html>",
                JLabel.CENTER);
        safetyNote.setFont(GuiTheme.SMALL_FONT);
        safetyNote.setForeground(GuiTheme.ERROR);
        safetyNote.setBackground(GuiTheme.ERROR_LIGHT);
        safetyNote.setOpaque(true);
        safetyNote.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(GuiTheme.ERROR, 1, true),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        root.add(safetyNote, BorderLayout.NORTH);

        // Controls + side-by-side cards
        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);

        JCheckBox woundsOnlyCheck = new JCheckBox("Show Wound Assessments Only (for Wound Photo Comparison)");
        woundsOnlyCheck.setFont(GuiTheme.BODY_FONT);
        woundsOnlyCheck.setOpaque(false);

        JComboBox<String> leftPicker = new JComboBox<>();
        JComboBox<String> rightPicker = new JComboBox<>();
        leftPicker.setFont(GuiTheme.BODY_FONT);
        rightPicker.setFont(GuiTheme.BODY_FONT);

        JLabel leftImg = new JLabel("No photo", JLabel.CENTER);
        JLabel rightImg = new JLabel("No photo", JLabel.CENTER);
        JTextArea leftText = createReadOnlyCompareArea();
        JTextArea rightText = createReadOnlyCompareArea();

        // Holder array of size 1 to avoid Collections while allowing lambda mutation
        final TCMAssessment[][] poolHolder = new TCMAssessment[][]{allForPatient};

        Runnable populatePickers = () -> {
            TCMAssessment[] pool;
            if (woundsOnlyCheck.isSelected()) {
                pool = filterByType(allForPatient, TCMAssessmentType.WOUND);
            } else {
                pool = allForPatient;
            }
            poolHolder[0] = pool;
            leftPicker.removeAllItems();
            rightPicker.removeAllItems();
            for (int i = 0; i < pool.length; i++) {
                String label = pool[i].getDateTime() + " - " + pool[i].getAssessmentType().getEnglishTitle()
                        + " (" + pool[i].getAssessmentId() + ")";
                leftPicker.addItem(label);
                rightPicker.addItem(label);
            }
            if (pool.length >= 2) {
                leftPicker.setSelectedIndex(1);  // earlier
                rightPicker.setSelectedIndex(0); // newer
            } else if (pool.length == 1) {
                leftPicker.setSelectedIndex(0);
                rightPicker.setSelectedIndex(0);
            }
        };

        Runnable refreshSides = () -> {
            TCMAssessment[] pool = poolHolder[0];
            updateCompareSide(pool, leftPicker.getSelectedIndex(), leftImg, leftText);
            updateCompareSide(pool, rightPicker.getSelectedIndex(), rightImg, rightText);
        };

        woundsOnlyCheck.addActionListener(e -> {
            populatePickers.run();
            refreshSides.run();
        });
        leftPicker.addActionListener(e -> refreshSides.run());
        rightPicker.addActionListener(e -> refreshSides.run());

        JPanel pickerBar = new JPanel();
        pickerBar.setOpaque(false);
        pickerBar.setLayout(new BoxLayout(pickerBar, BoxLayout.Y_AXIS));
        JPanel checkRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        checkRow.setOpaque(false);
        checkRow.add(woundsOnlyCheck);
        pickerBar.add(checkRow);

        JPanel pickRow = new JPanel(new GridLayout(1, 2, 12, 0));
        pickRow.setOpaque(false);
        JPanel pLeft = new JPanel(new BorderLayout(4, 0));
        pLeft.setOpaque(false);
        pLeft.add(GuiTheme.label("Assessment A:"), BorderLayout.WEST);
        pLeft.add(leftPicker, BorderLayout.CENTER);
        JPanel pRight = new JPanel(new BorderLayout(4, 0));
        pRight.setOpaque(false);
        pRight.add(GuiTheme.label("Assessment B:"), BorderLayout.WEST);
        pRight.add(rightPicker, BorderLayout.CENTER);
        pickRow.add(pLeft);
        pickRow.add(pRight);
        pickerBar.add(pickRow);
        body.add(pickerBar, BorderLayout.NORTH);

        JPanel split = new JPanel(new GridLayout(1, 2, 12, 0));
        split.setOpaque(false);
        split.add(buildCompareColumn("Assessment A", leftImg, leftText));
        split.add(buildCompareColumn("Assessment B", rightImg, rightText));
        body.add(split, BorderLayout.CENTER);

        root.add(body, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.CENTER));
        bottom.setOpaque(false);
        JButton closeBtn = GuiTheme.secondaryButton("Close");
        closeBtn.addActionListener(e -> dialog.dispose());
        bottom.add(closeBtn);
        root.add(bottom, BorderLayout.SOUTH);

        populatePickers.run();
        refreshSides.run();

        dialog.add(root, BorderLayout.CENTER);
        dialog.setVisible(true);
    }

    private static TCMAssessment[] filterByType(TCMAssessment[] source, TCMAssessmentType type) {
        int count = 0;
        for (int i = 0; i < source.length; i++) {
            if (source[i].getAssessmentType() == type) {
                count++;
            }
        }
        TCMAssessment[] out = new TCMAssessment[count];
        int idx = 0;
        for (int i = 0; i < source.length; i++) {
            if (source[i].getAssessmentType() == type) {
                out[idx++] = source[i];
            }
        }
        return out;
    }

    private static JPanel buildCompareColumn(String title, JLabel imgLabel, JTextArea textArea) {
        JPanel col = GuiTheme.card();
        col.setLayout(new BorderLayout(0, 8));
        col.add(GuiTheme.header(title), BorderLayout.NORTH);

        JPanel inner = new JPanel(new BorderLayout(0, 8));
        inner.setOpaque(false);
        imgLabel.setPreferredSize(new Dimension(260, 140));
        imgLabel.setFont(GuiTheme.SMALL_FONT);
        imgLabel.setForeground(GuiTheme.TEXT_MUTED);
        imgLabel.setBackground(GuiTheme.BACKGROUND);
        imgLabel.setOpaque(true);
        imgLabel.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        inner.add(imgLabel, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(textArea);
        scroll.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        inner.add(scroll, BorderLayout.CENTER);

        col.add(inner, BorderLayout.CENTER);
        return col;
    }

    private static JTextArea createReadOnlyCompareArea() {
        JTextArea area = new JTextArea();
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(GuiTheme.BODY_FONT);
        area.setBackground(GuiTheme.BACKGROUND);
        area.setForeground(GuiTheme.TEXT_DARK);
        area.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        return area;
    }

    private static void updateCompareSide(TCMAssessment[] pool, int index,
                                          JLabel imgLabel, JTextArea textArea) {
        if (pool == null || index < 0 || index >= pool.length) {
            imgLabel.setIcon(null);
            imgLabel.setText("No assessment selected");
            textArea.setText("Not enough matching assessments to compare.");
            return;
        }
        TCMAssessment a = pool[index];
        BufferedImage img = loadSafeImage(a.getImagePath());
        if (img != null) {
            imgLabel.setIcon(new ImageIcon(GuiTheme.scaleImageToFit(img, 250, 135)));
            imgLabel.setText(null);
        } else {
            imgLabel.setIcon(null);
            imgLabel.setText(a.getAssessmentType().isImageBased()
                    ? "No stored photo for this entry" : "Health Consultation (no photo)");
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Date: ").append(a.getDateTime()).append("\n")
                .append("Type: ").append(a.getAssessmentType().getFullTitle()).append("\n\n")
                .append(a.getResult().getObservationsHeading()).append(":\n")
                .append(a.getResult().getObservations()).append("\n\n")
                .append(a.getResult().getInterpretationHeading()).append(":\n")
                .append(a.getResult().getTcmInterpretation()).append("\n\n")
                .append("Warning Signs:\n")
                .append(a.getResult().getWarningSigns());
        textArea.setText(sb.toString());
        textArea.setCaretPosition(0);
    }

    private static BufferedImage loadSafeImage(String path) {
        if (!TCMImageRecord.isValidStoredPath(path)) {
            return null;
        }
        File f = new File(path);
        if (!f.exists() || !f.isFile()) {
            return null;
        }
        try {
            return ImageIO.read(f);
        } catch (IOException e) {
            return null;
        }
    }
}
