import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Main patient-facing GUI module for:
 *   AI Traditional Chinese Medicine Assistant
 *
 * Follows Wivo's Soft Minimalist Bento UI ("Clinical Calm") design language,
 * English-only and comfortable for elderly patients. Contains an internal CardLayout managing:
 *   1. Mandatory Disclaimer Gate (shown before first use in a session)
 *   2. Main TCM Dashboard (Category A: Tongue, Face, Wound; Category B: Consultation)
 *   3. Image Upload & AI Analysis screen (with preview, replace/remove, quality warning, loading bar)
 *   4. Health Consultation Questionnaire screen (9 optional questions + free text + loading bar)
 *   5. Structured Results screen (GuiTCMResultPanel)
 *
 * All AI operations execute on background SwingWorkers so the GUI never freezes.
 * Uses no Java Collections (plain arrays only).
 */
public class GuiTCMAssistantPanel extends JPanel {

    private static final String VIEW_DISCLAIMER = "DISCLAIMER";
    private static final String VIEW_DASHBOARD = "DASHBOARD";
    private static final String VIEW_IMAGE = "IMAGE";
    private static final String VIEW_CONSULTATION = "CONSULTATION";
    private static final String VIEW_RESULTS = "RESULTS";

    private static final String DISCLAIMER_TEXT =
            "AI Traditional Chinese Medicine Health Assessment Disclaimer\n\n"
            + "This feature provides AI-generated visual observations and general wellness "
            + "information inspired by Traditional Chinese Medicine.\n\n"
            + "The results are not medical diagnoses and should not replace professional medical "
            + "advice, examination, or treatment.\n\n"
            + "AI image analysis may be inaccurate due to lighting, image quality, individual "
            + "differences, and other factors.\n\n"
            + "This assistant will never change your prescribed medication schedule in Wivo. "
            + "Do not stop or adjust any medication without consulting your doctor.\n\n"
            + "Please consult a qualified healthcare professional if you experience persistent, "
            + "worsening, or concerning symptoms.\n\n"
            + "For medical emergencies, seek immediate medical assistance.";

    private final GuiMain app;
    private final TCMImageAnalysisService imageService;
    private final TCMHealthConsultationService consultationService;

    private Patient patient;
    private String acknowledgedPatientId = "";

    private final CardLayout subCards = new CardLayout();
    private final JPanel subHolder = new JPanel(subCards);

    // ---- Disclaimer view widgets ----
    private final JCheckBox disclaimerCheck = new JCheckBox(
            "I understand that this tool is for general wellness only and is NOT a medical diagnosis.");
    private final JButton acceptDisclaimerBtn = GuiTheme.primaryButton("Continue to TCM Assistant");

    // ---- Dashboard widgets ----
    private final JLabel dashboardPatientLabel = new JLabel(" ", JLabel.CENTER);
    private final JLabel apiStatusLabel = new JLabel(" ", JLabel.CENTER);
    private final JCheckBox demoModeCheck = new JCheckBox(
            "Use Demo / Mock Mode (simulated results when no live API key is configured)");

    // ---- Image analysis view widgets ----
    private TCMAssessmentType activeImageType = TCMAssessmentType.TONGUE;
    private TCMImageRecord pendingImageRecord;
    private final JLabel imageTitleLabel = new JLabel(" ", JLabel.CENTER);
    private final JLabel imageGuidanceLabel = new JLabel(" ");
    private final JLabel imagePreviewLabel = new JLabel("No image uploaded yet", JLabel.CENTER);
    private final JLabel imageMetaLabel = new JLabel("Supported formats: JPG, JPEG, PNG (max 10 MB)", JLabel.CENTER);
    private final JLabel imageQualityWarningLabel = new JLabel(" ");
    private final JTextField imageNotesField = GuiTheme.textField(28);
    private final JCheckBox retainPhotoCheck = new JCheckBox(
            "Keep this photo privately if I save the assessment (uncheck to save text summary only)", true);
    private final JButton uploadImageBtn = GuiTheme.macaronButton("Upload Image", GuiTheme.ButtonTone.SOFT_TEAL);
    private final JButton replaceImageBtn = GuiTheme.macaronButton("Replace Image", GuiTheme.ButtonTone.PALE_YELLOW);
    private final JButton removeImageBtn = GuiTheme.macaronButton("Remove Image", GuiTheme.ButtonTone.DUSTY_PINK);
    private final JButton analyseImageBtn = GuiTheme.macaronButton("Analyse Image", GuiTheme.ButtonTone.PRIMARY_GREEN);
    private final JButton imageBackBtn = GuiTheme.macaronButton("<  TCM Dashboard", GuiTheme.ButtonTone.NEUTRAL);
    private final JProgressBar imageProgressBar = new JProgressBar();
    private final JLabel imageLoadingLabel = new JLabel(" ", JLabel.CENTER);

    // ---- Consultation view widgets ----
    @SuppressWarnings("rawtypes")
    private final JComboBox[] questionBoxes =
            new JComboBox[TCMHealthConsultationService.QUESTIONS.length];
    private final JTextArea extraSymptomsArea = new JTextArea(4, 34);
    private final JButton submitConsultBtn = GuiTheme.macaronButton("Submit and Analyse", GuiTheme.ButtonTone.PRIMARY_GREEN);
    private final JButton clearConsultBtn = GuiTheme.macaronButton("Clear Form", GuiTheme.ButtonTone.PALE_YELLOW);
    private final JButton consultBackBtn = GuiTheme.macaronButton("<  TCM Dashboard", GuiTheme.ButtonTone.NEUTRAL);
    private final JProgressBar consultProgressBar = new JProgressBar();
    private final JLabel consultLoadingLabel = new JLabel(" ", JLabel.CENTER);

    // ---- Results view ----
    private final GuiTCMResultPanel resultPanel = new GuiTCMResultPanel();
    private String lastInputSubView = VIEW_DASHBOARD;
    private TCMAssessmentResult latestResult;
    private String latestPatientInput;
    private String latestDateTime;
    private TCMImageRecord latestImageRecord;
    private boolean latestRetainPhoto;

    public GuiTCMAssistantPanel(GuiMain app) {
        this.app = app;
        AIHelper sharedAI = app.getController().getAIHelper();
        this.imageService = new TCMImageAnalysisService(sharedAI);
        this.consultationService = new TCMHealthConsultationService(sharedAI);

        setOpaque(false);
        setLayout(new BorderLayout());

        subHolder.setOpaque(false);
        subHolder.add(buildDisclaimerView(), VIEW_DISCLAIMER);
        subHolder.add(buildDashboardView(), VIEW_DASHBOARD);
        subHolder.add(buildImageAnalysisView(), VIEW_IMAGE);
        subHolder.add(buildConsultationView(), VIEW_CONSULTATION);
        subHolder.add(resultPanel, VIEW_RESULTS);
        add(subHolder, BorderLayout.CENTER);

        resultPanel.setActions(
                () -> showSubView(lastInputSubView == null ? VIEW_DASHBOARD : lastInputSubView),
                this::saveCurrentAssessment,
                () -> {
                    if (patient != null) {
                        app.openTCMHistoryFor(patient);
                    }
                },
                () -> showSubView(VIEW_DASHBOARD),
                () -> app.goBackOr(GuiMain.PATIENT)
        );
    }

    /** Opens the TCM Assistant for the logged-in patient. */
    public void openFor(Patient p) {
        this.patient = p;
        dashboardPatientLabel.setText("Patient: " + p.getName() + " (" + p.getId() + ")");
        refreshApiStatusBanner();

        if (!p.getId().equals(acknowledgedPatientId)) {
            disclaimerCheck.setSelected(false);
            acceptDisclaimerBtn.setEnabled(false);
            showSubView(VIEW_DISCLAIMER);
        } else {
            showSubView(VIEW_DASHBOARD);
        }
    }

    private void showSubView(String name) {
        subCards.show(subHolder, name);
        revalidate();
        repaint();
        app.scrollToTop();
    }

    private void refreshApiStatusBanner() {
        boolean configured = imageService.isLiveAIAvailable();
        if (configured) {
            apiStatusLabel.setText("AI Status: Live Vision & Text AI API configured.");
            apiStatusLabel.setForeground(GuiTheme.SUCCESS);
            apiStatusLabel.setBackground(GuiTheme.SUCCESS_LIGHT);
        } else {
            apiStatusLabel.setText("AI Status: No API key detected (set WIVO_AI_API_KEY or config.txt) - Demo Mode available.");
            apiStatusLabel.setForeground(GuiTheme.WARNING);
            apiStatusLabel.setBackground(GuiTheme.WARNING_LIGHT);
            demoModeCheck.setSelected(true);
        }
    }

    // ==================== VIEW 1: MANDATORY DISCLAIMER ====================

    private JPanel buildDisclaimerView() {
        JPanel wrapper = new JPanel();
        wrapper.setOpaque(false);
        wrapper.setLayout(new BoxLayout(wrapper, BoxLayout.Y_AXIS));

        wrapper.add(Box.createVerticalStrut(6));
        wrapper.add(GuiTheme.pageHeader("Medical Safety & Disclaimer",
                "Please review this important wellness notice before continuing",
                "<  Back", e -> app.goBackOr(GuiMain.PATIENT)));
        wrapper.add(Box.createVerticalStrut(12));

        JPanel card = GuiTheme.card();
        card.setMaximumSize(new Dimension(680, 440));
        card.setAlignmentX(CENTER_ALIGNMENT);
        card.setLayout(new BorderLayout(0, 12));

        JTextArea area = new JTextArea(DISCLAIMER_TEXT);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.PLAIN, 14));
        area.setForeground(GuiTheme.TEXT_DARK);
        area.setBackground(GuiTheme.BACKGROUND);
        area.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        JScrollPane scroll = new JScrollPane(area);
        scroll.setPreferredSize(new Dimension(560, 235));
        scroll.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        card.add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel();
        footer.setOpaque(false);
        footer.setLayout(new BoxLayout(footer, BoxLayout.Y_AXIS));

        disclaimerCheck.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.BOLD, 13));
        disclaimerCheck.setForeground(GuiTheme.TEXT_DARK);
        disclaimerCheck.setOpaque(false);
        disclaimerCheck.setAlignmentX(CENTER_ALIGNMENT);
        disclaimerCheck.addActionListener(e -> acceptDisclaimerBtn.setEnabled(disclaimerCheck.isSelected()));
        footer.add(disclaimerCheck);
        footer.add(Box.createVerticalStrut(12));

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        btns.setOpaque(false);
        acceptDisclaimerBtn.setEnabled(false);
        acceptDisclaimerBtn.setPreferredSize(new Dimension(230, 38));
        acceptDisclaimerBtn.addActionListener(e -> {
            if (patient != null) {
                acknowledgedPatientId = patient.getId();
            }
            showSubView(VIEW_DASHBOARD);
        });
        JButton backBtn = GuiTheme.pillButton(
                "<  Return to Dashboard", GuiTheme.CARD, GuiTheme.TEXT_DARK, GuiTheme.BORDER);
        backBtn.setPreferredSize(new Dimension(200, 38));
        backBtn.addActionListener(e -> app.goBackOr(GuiMain.PATIENT));
        btns.add(backBtn);
        btns.add(acceptDisclaimerBtn);
        footer.add(btns);

        card.add(footer, BorderLayout.SOUTH);
        wrapper.add(card);
        wrapper.add(Box.createVerticalGlue());
        return wrapper;
    }

    // ==================== VIEW 2: MAIN TCM DASHBOARD ====================

    private JPanel buildDashboardView() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        panel.add(Box.createVerticalStrut(6));
        panel.add(GuiTheme.pageHeader("AI Traditional Chinese Medicine Assistant",
                "Explore your well-being through visual assessments and TCM-inspired wellness guidance",
                "<  Back", e -> app.goBackOr(GuiMain.PATIENT)));
        panel.add(Box.createVerticalStrut(4));

        dashboardPatientLabel.setFont(GuiTheme.SMALL_FONT);
        dashboardPatientLabel.setForeground(GuiTheme.TEXT_MUTED);
        dashboardPatientLabel.setAlignmentX(CENTER_ALIGNMENT);
        panel.add(dashboardPatientLabel);
        panel.add(Box.createVerticalStrut(10));

        // ---- Category A: Visual Health Assessment ----
        JLabel catA = GuiTheme.header("Category A: AI Visual Health Assessment");
        catA.setAlignmentX(CENTER_ALIGNMENT);
        panel.add(catA);
        panel.add(Box.createVerticalStrut(8));

        JPanel gridA = new JPanel(new GridLayout(1, 3, 12, 12));
        gridA.setOpaque(false);
        gridA.setMaximumSize(new Dimension(680, 255));
        gridA.add(buildOptionCard(TCMAssessmentType.TONGUE, () -> openImageAssessment(TCMAssessmentType.TONGUE)));
        gridA.add(buildOptionCard(TCMAssessmentType.FACE, () -> openImageAssessment(TCMAssessmentType.FACE)));
        gridA.add(buildOptionCard(TCMAssessmentType.WOUND, () -> openImageAssessment(TCMAssessmentType.WOUND)));
        panel.add(gridA);
        panel.add(Box.createVerticalStrut(14));

        // ---- Category B: Health Consultation ----
        JLabel catB = GuiTheme.header("Category B: AI Health Consultation");
        catB.setAlignmentX(CENTER_ALIGNMENT);
        panel.add(catB);
        panel.add(Box.createVerticalStrut(8));

        JPanel consultCard = buildWideOptionCard(TCMAssessmentType.CONSULTATION, this::openConsultation);
        consultCard.setMaximumSize(new Dimension(680, 118));
        panel.add(consultCard);
        panel.add(Box.createVerticalStrut(12));

        // ---- Mode & History controls ----
        JPanel controlCard = GuiTheme.card();
        controlCard.setMaximumSize(new Dimension(680, 145));
        controlCard.setLayout(new BoxLayout(controlCard, BoxLayout.Y_AXIS));

        apiStatusLabel.setFont(GuiTheme.SMALL_FONT);
        apiStatusLabel.setOpaque(true);
        apiStatusLabel.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        apiStatusLabel.setAlignmentX(CENTER_ALIGNMENT);
        controlCard.add(apiStatusLabel);
        controlCard.add(Box.createVerticalStrut(6));

        demoModeCheck.setFont(GuiTheme.SMALL_FONT);
        demoModeCheck.setForeground(GuiTheme.TEXT_DARK);
        demoModeCheck.setOpaque(false);
        demoModeCheck.setAlignmentX(CENTER_ALIGNMENT);
        controlCard.add(demoModeCheck);
        controlCard.add(Box.createVerticalStrut(10));

        JPanel bottomButtons = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        bottomButtons.setOpaque(false);
        JButton historyBtn = GuiTheme.macaronButton("View Previous Assessments", GuiTheme.ButtonTone.PASTEL_BLUE);
        historyBtn.setPreferredSize(new Dimension(220, 38));
        historyBtn.addActionListener(e -> {
            if (patient != null) {
                app.openTCMHistoryFor(patient);
            }
        });
        JButton backDashBtn = GuiTheme.pillButton(
                "<  Return to Dashboard", GuiTheme.CARD, GuiTheme.TEXT_DARK, GuiTheme.BORDER);
        backDashBtn.setPreferredSize(new Dimension(200, 38));
        backDashBtn.addActionListener(e -> app.goBackOr(GuiMain.PATIENT));
        bottomButtons.add(historyBtn);
        bottomButtons.add(backDashBtn);
        controlCard.add(bottomButtons);

        panel.add(controlCard);
        panel.add(Box.createVerticalGlue());
        return panel;
    }

    private JPanel buildOptionCard(TCMAssessmentType type, Runnable onStart) {
        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(0, 8));
        card.setPreferredSize(new Dimension(208, 258));

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));

        JLabel iconLabel = new JLabel(createFeatureIcon(type), JLabel.CENTER);
        iconLabel.setAlignmentX(CENTER_ALIGNMENT);
        top.add(iconLabel);
        top.add(Box.createVerticalStrut(6));

        String displayHeading = (type == TCMAssessmentType.FACE)
                ? "Facial Complexion<br>Analysis" : type.getEnglishTitle();
        JLabel title = new JLabel("<html><div style='text-align:center; width:140px;'><b>"
                + displayHeading + "</b></div></html>",
                JLabel.CENTER);
        title.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.BOLD, 13));
        title.setForeground(GuiTheme.TEXT_DARK);
        title.setAlignmentX(CENTER_ALIGNMENT);
        top.add(title);
        card.add(top, BorderLayout.NORTH);

        JLabel desc = new JLabel("<html><div style='text-align:center; width:126px;'>" + type.getDescription() + "</div></html>",
                JLabel.CENTER);
        desc.setFont(GuiTheme.SMALL_FONT);
        desc.setForeground(GuiTheme.TEXT_MUTED);
        card.add(desc, BorderLayout.CENTER);

        GuiTheme.ButtonTone cardTone = (type == TCMAssessmentType.TONGUE)
                ? GuiTheme.ButtonTone.LIGHT_SAGE
                : (type == TCMAssessmentType.FACE ? GuiTheme.ButtonTone.SOFT_TEAL : GuiTheme.ButtonTone.SOFT_PEACH);
        JButton startBtn = GuiTheme.macaronButton("Start Analysis", cardTone);
        startBtn.setPreferredSize(new Dimension(148, 36));
        startBtn.addActionListener(e -> onStart.run());
        JPanel btnWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        btnWrap.setOpaque(false);
        btnWrap.add(startBtn);
        card.add(btnWrap, BorderLayout.SOUTH);

        return card;
    }

    private JPanel buildWideOptionCard(TCMAssessmentType type, Runnable onStart) {
        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(14, 0));

        JLabel iconLabel = new JLabel(createFeatureIcon(type), JLabel.CENTER);
        card.add(iconLabel, BorderLayout.WEST);

        JPanel textCol = new JPanel();
        textCol.setOpaque(false);
        textCol.setLayout(new BoxLayout(textCol, BoxLayout.Y_AXIS));
        JLabel title = GuiTheme.header(type.getFullTitle());
        title.setAlignmentX(LEFT_ALIGNMENT);
        JLabel desc = new JLabel("<html><div style='width:320px;'>" + type.getDescription() + "</div></html>");
        desc.setFont(GuiTheme.BODY_FONT);
        desc.setForeground(GuiTheme.TEXT_MUTED);
        desc.setAlignmentX(LEFT_ALIGNMENT);
        textCol.add(title);
        textCol.add(Box.createVerticalStrut(4));
        textCol.add(desc);
        card.add(textCol, BorderLayout.CENTER);

        JButton startBtn = GuiTheme.macaronButton("Start Analysis", GuiTheme.ButtonTone.PRIMARY_GREEN);
        startBtn.setPreferredSize(new Dimension(150, 38));
        startBtn.addActionListener(e -> onStart.run());
        JPanel rightWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 10));
        rightWrap.setOpaque(false);
        rightWrap.add(startBtn);
        card.add(rightWrap, BorderLayout.EAST);
        return card;
    }

    // ==================== VIEW 3: IMAGE UPLOAD & ANALYSIS ====================

    private JPanel buildImageAnalysisView() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        panel.add(Box.createVerticalStrut(6));
        panel.add(GuiTheme.pageHeader(imageTitleLabel,
                "Upload a clear JPG, JPEG, or PNG photograph for preliminary observations",
                "<  Back", e -> showSubView(VIEW_DASHBOARD)));
        panel.add(Box.createVerticalStrut(8));

        JPanel card = GuiTheme.card();
        card.setMaximumSize(new Dimension(670, Integer.MAX_VALUE));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        imageGuidanceLabel.setFont(GuiTheme.SMALL_FONT);
        imageGuidanceLabel.setForeground(GuiTheme.PRIMARY_DARK);
        imageGuidanceLabel.setBackground(GuiTheme.PRIMARY_LIGHT);
        imageGuidanceLabel.setOpaque(true);
        imageGuidanceLabel.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        imageGuidanceLabel.setAlignmentX(CENTER_ALIGNMENT);
        card.add(imageGuidanceLabel);
        card.add(Box.createVerticalStrut(10));

        // Image preview box
        imagePreviewLabel.setPreferredSize(new Dimension(320, 210));
        imagePreviewLabel.setMaximumSize(new Dimension(360, 220));
        imagePreviewLabel.setFont(GuiTheme.BODY_FONT);
        imagePreviewLabel.setForeground(GuiTheme.TEXT_MUTED);
        imagePreviewLabel.setBackground(GuiTheme.BACKGROUND);
        imagePreviewLabel.setOpaque(true);
        imagePreviewLabel.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 2, true));
        imagePreviewLabel.setAlignmentX(CENTER_ALIGNMENT);
        card.add(imagePreviewLabel);
        card.add(Box.createVerticalStrut(6));

        imageMetaLabel.setFont(GuiTheme.SMALL_FONT);
        imageMetaLabel.setForeground(GuiTheme.TEXT_MUTED);
        imageMetaLabel.setAlignmentX(CENTER_ALIGNMENT);
        card.add(imageMetaLabel);

        imageQualityWarningLabel.setFont(GuiTheme.SMALL_FONT);
        imageQualityWarningLabel.setForeground(GuiTheme.WARNING);
        imageQualityWarningLabel.setBackground(GuiTheme.WARNING_LIGHT);
        imageQualityWarningLabel.setOpaque(true);
        imageQualityWarningLabel.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        imageQualityWarningLabel.setAlignmentX(CENTER_ALIGNMENT);
        imageQualityWarningLabel.setVisible(false);
        card.add(Box.createVerticalStrut(6));
        card.add(imageQualityWarningLabel);
        card.add(Box.createVerticalStrut(10));

        // Upload / Replace / Remove buttons
        JPanel uploadRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        uploadRow.setOpaque(false);
        uploadImageBtn.setPreferredSize(new Dimension(150, 36));
        replaceImageBtn.setPreferredSize(new Dimension(150, 36));
        removeImageBtn.setPreferredSize(new Dimension(145, 36));
        uploadImageBtn.addActionListener(e -> chooseImageFile());
        replaceImageBtn.addActionListener(e -> chooseImageFile());
        removeImageBtn.addActionListener(e -> clearPendingImage());
        uploadRow.add(uploadImageBtn);
        uploadRow.add(replaceImageBtn);
        uploadRow.add(removeImageBtn);
        card.add(uploadRow);
        card.add(Box.createVerticalStrut(12));

        // Optional notes field
        JPanel notesRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        notesRow.setOpaque(false);
        notesRow.add(GuiTheme.label("Optional symptoms / notes:"));
        notesRow.add(imageNotesField);
        card.add(notesRow);
        card.add(Box.createVerticalStrut(6));

        retainPhotoCheck.setFont(GuiTheme.SMALL_FONT);
        retainPhotoCheck.setForeground(GuiTheme.TEXT_MUTED);
        retainPhotoCheck.setOpaque(false);
        retainPhotoCheck.setAlignmentX(CENTER_ALIGNMENT);
        card.add(retainPhotoCheck);
        card.add(Box.createVerticalStrut(10));

        // Loading indicator
        imageProgressBar.setIndeterminate(true);
        imageProgressBar.setVisible(false);
        imageProgressBar.setMaximumSize(new Dimension(320, 16));
        imageProgressBar.setAlignmentX(CENTER_ALIGNMENT);
        imageLoadingLabel.setFont(GuiTheme.BODY_FONT);
        imageLoadingLabel.setForeground(GuiTheme.PRIMARY);
        imageLoadingLabel.setAlignmentX(CENTER_ALIGNMENT);
        card.add(imageProgressBar);
        card.add(Box.createVerticalStrut(4));
        card.add(imageLoadingLabel);
        card.add(Box.createVerticalStrut(10));

        // Analyse & Back buttons
        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        actionRow.setOpaque(false);
        analyseImageBtn.setPreferredSize(new Dimension(190, 40));
        imageBackBtn.setPreferredSize(new Dimension(190, 40));
        analyseImageBtn.addActionListener(e -> runImageAnalysis(demoModeCheck.isSelected()));
        imageBackBtn.addActionListener(e -> showSubView(VIEW_DASHBOARD));
        actionRow.add(imageBackBtn);
        actionRow.add(analyseImageBtn);
        card.add(actionRow);

        panel.add(card);
        panel.add(Box.createVerticalGlue());
        return panel;
    }

    private void openImageAssessment(TCMAssessmentType type) {
        this.activeImageType = type;
        imageTitleLabel.setText(type.getFullTitle());
        if (type == TCMAssessmentType.TONGUE) {
            imageGuidanceLabel.setText(
                    "<html><div style='width:480px;'><b>Photo Tips (Tongue Analysis):</b> "
                    + "Take a clear photo in natural daylight, relax your tongue gently, and avoid drinking "
                    + "coffee, tea, or coloured drinks right before taking the photo.</div></html>");
        } else if (type == TCMAssessmentType.FACE) {
            imageGuidanceLabel.setText(
                    "<html><div style='width:480px;'><b>Photo Tips (Facial Complexion Analysis):</b> "
                    + "Upload a clear, front-facing photograph in natural lighting. Avoid heavy filters, "
                    + "makeup, and strong colour adjustments where possible.</div></html>");
        } else {
            imageGuidanceLabel.setText(
                    "<html><div style='width:480px;'><b>Wound Safety Notice:</b> "
                    + "Take a clear, well-lit photo without touching the open wound. "
                    + "For uncontrolled bleeding, rapidly spreading redness, fever, or severe pain, "
                    + "seek urgent medical care immediately instead of waiting for AI analysis.</div></html>");
        }
        clearPendingImage();
        imageNotesField.setText("");
        retainPhotoCheck.setSelected(true);
        setImageLoadingState(false, " ");
        showSubView(VIEW_IMAGE);
    }

    private void chooseImageFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Select Photograph (JPG, JPEG, or PNG)");
        chooser.setFileFilter(new FileNameExtensionFilter("Images (JPG, JPEG, PNG)", "jpg", "jpeg", "png"));
        if (chooser.showOpenDialog(GuiDialog.resolveOwnerWindow(this)) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File selected = chooser.getSelectedFile();
        try {
            TCMImageRecord rec = TCMImageRecord.loadAndValidate(selected);
            this.pendingImageRecord = rec;
            BufferedImage scaled = GuiTheme.scaleImageToFit(rec.getImage(), 310, 200);
            imagePreviewLabel.setIcon(new ImageIcon(scaled));
            imagePreviewLabel.setText(null);
            imageMetaLabel.setText("Loaded: " + selected.getName() + " (" + rec.getSummaryMeta() + ")");
            if (rec.hasQualityWarning()) {
                imageQualityWarningLabel.setText("<html><div style='width:520px;'><b>Image Quality Notice:</b> "
                        + rec.getQualityWarning() + "</div></html>");
                imageQualityWarningLabel.setVisible(true);
            } else {
                imageQualityWarningLabel.setVisible(false);
            }
            updateImageButtonStates();
        } catch (InvalidTCMImageException ex) {
            GuiDialog.showError(this, "Invalid Image", ex.getMessage());
        }
    }

    private void clearPendingImage() {
        this.pendingImageRecord = null;
        imagePreviewLabel.setIcon(null);
        imagePreviewLabel.setText("No image uploaded yet");
        imageMetaLabel.setText("Supported formats: JPG, JPEG, PNG (max 10 MB)");
        imageQualityWarningLabel.setVisible(false);
        updateImageButtonStates();
    }

    private void updateImageButtonStates() {
        boolean hasImg = (pendingImageRecord != null);
        replaceImageBtn.setEnabled(hasImg);
        removeImageBtn.setEnabled(hasImg);
        analyseImageBtn.setEnabled(hasImg);
    }

    private void setImageLoadingState(boolean loading, String msg) {
        imageProgressBar.setVisible(loading);
        imageLoadingLabel.setText(msg);
        uploadImageBtn.setEnabled(!loading);
        replaceImageBtn.setEnabled(!loading && pendingImageRecord != null);
        removeImageBtn.setEnabled(!loading && pendingImageRecord != null);
        analyseImageBtn.setEnabled(!loading && pendingImageRecord != null);
        imageBackBtn.setEnabled(!loading);
        imageNotesField.setEnabled(!loading);
    }

    private void runImageAnalysis(boolean useDemo) {
        if (patient == null) {
            return;
        }
        if (pendingImageRecord == null) {
            GuiDialog.showWarning(this, "No Image Uploaded",
                    "Please upload a valid JPG, JPEG, or PNG image first.");
            return;
        }

        final String pid = patient.getId();
        final TCMAssessmentType type = activeImageType;
        final TCMImageRecord imgRec = pendingImageRecord;
        final String notes = imageNotesField.getText().trim();
        final boolean retainPhoto = retainPhotoCheck.isSelected();

        setImageLoadingState(true, useDemo
                ? "Generating clearly-labelled Demo Mode assessment..."
                : "Analysing your photograph with AI... Please wait.");

        new SwingWorker<TCMAssessmentResult, Void>() {
            private Exception error;

            @Override
            protected TCMAssessmentResult doInBackground() {
                try {
                    return imageService.analyseImage(pid, type, imgRec, notes, useDemo);
                } catch (Exception ex) {
                    this.error = ex;
                    return null;
                }
            }

            @Override
            protected void done() {
                setImageLoadingState(false, " ");
                try {
                    TCMAssessmentResult res = get();
                    if (res != null) {
                        presentResult(res, notes, imgRec, retainPhoto);
                    } else if (error != null) {
                        handleAnalysisFailure(error.getMessage(), () -> runImageAnalysis(true));
                    }
                } catch (Exception ex) {
                    handleAnalysisFailure("Unexpected error while running AI analysis.",
                            () -> runImageAnalysis(true));
                }
            }
        }.execute();
    }

    // ==================== VIEW 4: HEALTH CONSULTATION ====================

    @SuppressWarnings("unchecked")
    private JPanel buildConsultationView() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        panel.add(Box.createVerticalStrut(6));
        panel.add(GuiTheme.pageHeader("AI Health Consultation",
                "Answer any questions that apply to you (none are mandatory) and add extra symptoms below",
                "<  Back", e -> showSubView(VIEW_DASHBOARD)));
        panel.add(Box.createVerticalStrut(10));

        JPanel card = GuiTheme.card();
        card.setMaximumSize(new Dimension(670, 560));
        card.setLayout(new BorderLayout(0, 10));

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        for (int i = 0; i < TCMHealthConsultationService.QUESTIONS.length; i++) {
            JPanel qRow = new JPanel(new BorderLayout(0, 4));
            qRow.setOpaque(false);
            qRow.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
            qRow.setMaximumSize(new Dimension(600, 62));
            qRow.setAlignmentX(LEFT_ALIGNMENT);

            JLabel qLabel = new JLabel(TCMHealthConsultationService.QUESTIONS[i]);
            qLabel.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.BOLD, 13));
            qLabel.setForeground(GuiTheme.TEXT_DARK);
            qRow.add(qLabel, BorderLayout.NORTH);

            JComboBox<String> box = new JComboBox<>(TCMHealthConsultationService.QUESTION_OPTIONS[i]);
            box.setFont(GuiTheme.BODY_FONT);
            box.setBackground(GuiTheme.CARD);
            box.setForeground(GuiTheme.TEXT_DARK);
            box.setPreferredSize(new Dimension(520, 30));
            box.setMaximumSize(new Dimension(560, 32));
            questionBoxes[i] = box;
            qRow.add(box, BorderLayout.CENTER);
            form.add(qRow);
        }

        JLabel extraLabel = new JLabel("Additional symptoms, duration, or health details (optional):");
        extraLabel.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.BOLD, 13));
        extraLabel.setForeground(GuiTheme.TEXT_DARK);
        extraLabel.setAlignmentX(LEFT_ALIGNMENT);
        form.add(extraLabel);
        form.add(Box.createVerticalStrut(4));

        extraSymptomsArea.setLineWrap(true);
        extraSymptomsArea.setWrapStyleWord(true);
        extraSymptomsArea.setFont(GuiTheme.BODY_FONT);
        extraSymptomsArea.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        JScrollPane textScroll = new JScrollPane(extraSymptomsArea);
        textScroll.setPreferredSize(new Dimension(520, 82));
        textScroll.setMaximumSize(new Dimension(580, 90));
        textScroll.setAlignmentX(LEFT_ALIGNMENT);
        textScroll.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        form.add(textScroll);

        JScrollPane formScroll = new JScrollPane(form);
        formScroll.setPreferredSize(new Dimension(580, 390));
        formScroll.setBorder(null);
        formScroll.getViewport().setBackground(GuiTheme.CARD);
        formScroll.getVerticalScrollBar().setUnitIncrement(16);
        card.add(formScroll, BorderLayout.CENTER);

        // Footer: progress bar + submit/clear/back
        JPanel footer = new JPanel();
        footer.setOpaque(false);
        footer.setLayout(new BoxLayout(footer, BoxLayout.Y_AXIS));

        consultProgressBar.setIndeterminate(true);
        consultProgressBar.setVisible(false);
        consultProgressBar.setMaximumSize(new Dimension(320, 16));
        consultProgressBar.setAlignmentX(CENTER_ALIGNMENT);
        consultLoadingLabel.setFont(GuiTheme.BODY_FONT);
        consultLoadingLabel.setForeground(GuiTheme.PRIMARY);
        consultLoadingLabel.setAlignmentX(CENTER_ALIGNMENT);
        footer.add(consultProgressBar);
        footer.add(Box.createVerticalStrut(4));
        footer.add(consultLoadingLabel);
        footer.add(Box.createVerticalStrut(8));

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        btnRow.setOpaque(false);
        submitConsultBtn.setPreferredSize(new Dimension(190, 38));
        clearConsultBtn.setPreferredSize(new Dimension(120, 38));
        consultBackBtn.setPreferredSize(new Dimension(210, 38));
        submitConsultBtn.addActionListener(e -> runConsultation(demoModeCheck.isSelected()));
        clearConsultBtn.addActionListener(e -> resetConsultationForm());
        consultBackBtn.addActionListener(e -> showSubView(VIEW_DASHBOARD));
        btnRow.add(consultBackBtn);
        btnRow.add(clearConsultBtn);
        btnRow.add(submitConsultBtn);
        footer.add(btnRow);

        card.add(footer, BorderLayout.SOUTH);
        panel.add(card);
        panel.add(Box.createVerticalGlue());
        return panel;
    }

    private void openConsultation() {
        resetConsultationForm();
        setConsultLoadingState(false, " ");
        showSubView(VIEW_CONSULTATION);
    }

    private void resetConsultationForm() {
        for (int i = 0; i < questionBoxes.length; i++) {
            questionBoxes[i].setSelectedIndex(0);
        }
        extraSymptomsArea.setText("");
    }

    private void setConsultLoadingState(boolean loading, String msg) {
        consultProgressBar.setVisible(loading);
        consultLoadingLabel.setText(msg);
        submitConsultBtn.setEnabled(!loading);
        clearConsultBtn.setEnabled(!loading);
        consultBackBtn.setEnabled(!loading);
        extraSymptomsArea.setEnabled(!loading);
        for (int i = 0; i < questionBoxes.length; i++) {
            questionBoxes[i].setEnabled(!loading);
        }
    }

    private void runConsultation(boolean useDemo) {
        if (patient == null) {
            return;
        }
        final String[] answers = new String[questionBoxes.length];
        for (int i = 0; i < questionBoxes.length; i++) {
            Object sel = questionBoxes[i].getSelectedItem();
            answers[i] = (sel == null) ? "" : sel.toString();
        }
        final String extra = extraSymptomsArea.getText().trim();
        final String formatted = consultationService.formatPatientResponses(answers, extra);
        if (formatted.isEmpty()) {
            GuiDialog.showWarning(this, "Information Needed",
                    "Please answer at least one question or describe your symptoms before submitting.");
            return;
        }

        final String pid = patient.getId();
        setConsultLoadingState(true, useDemo
                ? "Generating clearly-labelled Demo Mode consultation..."
                : "Reviewing your wellness information with AI... Please wait.");

        new SwingWorker<TCMAssessmentResult, Void>() {
            private Exception error;

            @Override
            protected TCMAssessmentResult doInBackground() {
                try {
                    return consultationService.runConsultation(pid, answers, extra, useDemo);
                } catch (Exception ex) {
                    this.error = ex;
                    return null;
                }
            }

            @Override
            protected void done() {
                setConsultLoadingState(false, " ");
                try {
                    TCMAssessmentResult res = get();
                    if (res != null) {
                        presentResult(res, formatted, null, false);
                    } else if (error != null) {
                        handleAnalysisFailure(error.getMessage(), () -> runConsultation(true));
                    }
                } catch (Exception ex) {
                    handleAnalysisFailure("Unexpected error while running health consultation.",
                            () -> runConsultation(true));
                }
            }
        }.execute();
    }

    // ==================== SHARED RESULT & SAVE WORKFLOW ====================

    private void presentResult(TCMAssessmentResult result,
                               String patientInput,
                               TCMImageRecord imageRecord,
                               boolean retainPhoto) {
        this.lastInputSubView = result.getAssessmentType().isImageBased() ? VIEW_IMAGE : VIEW_CONSULTATION;
        this.latestResult = result;
        this.latestPatientInput = patientInput;
        this.latestDateTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        this.latestImageRecord = imageRecord;
        this.latestRetainPhoto = retainPhoto;

        String patientDisplay = (patient == null)
                ? "Patient" : (patient.getName() + " (" + patient.getId() + ")");
        BufferedImage thumb = (imageRecord == null) ? null : imageRecord.getImage();
        resultPanel.displayResult(result, patientDisplay, latestDateTime, patientInput, thumb);
        showSubView(VIEW_RESULTS);
    }

    private void saveCurrentAssessment() {
        if (patient == null || latestResult == null) {
            return;
        }
        try {
            TCMAssessment saved = app.getController().createAndSaveTCMAssessment(
                    patient,
                    latestResult,
                    latestDateTime,
                    latestPatientInput,
                    latestRetainPhoto ? latestImageRecord : null);
            resultPanel.markSaved(saved.getAssessmentId());
            GuiDialog.showSuccess(this, "Assessment Saved",
                    "Assessment saved successfully.\n\nRecord ID: " + saved.getAssessmentId()
                            + "\nType: " + saved.getAssessmentType().getFullTitle()
                            + (saved.hasStoredImage()
                            ? "\nPhoto stored privately in local Wivo data folder."
                            : "\nText summary saved (no photo retained)."));
        } catch (PillBoxException ex) {
            GuiDialog.showError(this, "Could Not Save Assessment", ex.getMessage());
        }
    }

    private void handleAnalysisFailure(String message, Runnable onTryDemo) {
        boolean tryDemo = GuiDialog.showChoice(
                this,
                "AI Service Unavailable",
                message + "\n\nWould you like to preview a clearly-labelled Demo Mode result instead?",
                "Try Demo Mode",
                "Close");
        if (tryDemo && onTryDemo != null) {
            onTryDemo.run();
        }
    }

    // ==================== CUSTOM VECTOR ICONS (NO EXTERNAL ASSETS) ====================

    private static Icon createFeatureIcon(TCMAssessmentType type) {
        return new Icon() {
            @Override
            public int getIconWidth() { return 46; }

            @Override
            public int getIconHeight() { return 46; }

            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.translate(x, y);

                // Soft sage circle badge
                g2.setColor(GuiTheme.PRIMARY_LIGHT);
                g2.fillOval(2, 2, 42, 42);
                g2.setColor(GuiTheme.PRIMARY);
                g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

                if (type == TCMAssessmentType.TONGUE) {
                    // Stylised tongue outline + centre line in Clinical Teal
                    g2.setColor(GuiTheme.PRIMARY);
                    g2.fillRoundRect(15, 13, 16, 20, 14, 14);
                    g2.setColor(Color.WHITE);
                    g2.drawLine(23, 17, 23, 28);
                } else if (type == TCMAssessmentType.FACE) {
                    // Friendly calm face silhouette
                    g2.drawOval(13, 11, 20, 24);
                    g2.fillOval(18, 19, 3, 3);
                    g2.fillOval(25, 19, 3, 3);
                    g2.drawArc(18, 23, 10, 6, 200, 140);
                } else if (type == TCMAssessmentType.WOUND) {
                    // Clean clinical care cross in Muted Terracotta
                    g2.setColor(GuiTheme.ERROR);
                    g2.fillRoundRect(19, 12, 8, 22, 4, 4);
                    g2.fillRoundRect(12, 19, 22, 8, 4, 4);
                    g2.setColor(GuiTheme.PRIMARY_DARK);
                    g2.drawRoundRect(19, 12, 8, 22, 4, 4);
                    g2.drawRoundRect(12, 19, 22, 8, 4, 4);
                } else {
                    // Chat / leaf consultation bubble
                    g2.drawRoundRect(11, 12, 24, 18, 8, 8);
                    g2.drawLine(17, 30, 15, 35);
                    g2.drawLine(15, 35, 22, 30);
                    g2.drawLine(16, 19, 30, 19);
                    g2.drawLine(16, 24, 26, 24);
                }
                g2.dispose();
            }
        };
    }
}
