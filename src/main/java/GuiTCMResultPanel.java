import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.image.BufferedImage;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

/**
 * Displays structured AI Traditional Chinese Medicine assessment results using
 * clearly separated, accessible cards matching Wivo's GuiTheme.
 *
 * Provides buttons to Save Assessment, View Previous Assessments, start a
 * New Assessment, or Return to Dashboard. Uses no Java Collections.
 */
public class GuiTCMResultPanel extends JPanel {

    private final JPanel sectionsContainer = new JPanel();
    private final JLabel headerTitle = new JLabel("AI Assessment Results");
    private final JLabel metaLabel = new JLabel(" ");
    private final JLabel demoBanner = new JLabel(" ", JLabel.CENTER);

    private final JButton saveButton = GuiTheme.macaronButton("Save Assessment", GuiTheme.ButtonTone.SAGE_GREEN);
    private final JButton historyButton = GuiTheme.macaronButton("View Previous Assessments", GuiTheme.ButtonTone.PASTEL_BLUE);
    private final JButton newAnalysisButton = GuiTheme.macaronButton("TCM Dashboard", GuiTheme.ButtonTone.LIGHT_SAGE);
    private final JButton dashboardButton = GuiTheme.macaronButton("Patient Dashboard", GuiTheme.ButtonTone.NEUTRAL);

    private Runnable onBackAction;
    private Runnable onSaveAction;
    private Runnable onHistoryAction;
    private Runnable onNewAnalysisAction;
    private Runnable onDashboardAction;

    public GuiTCMResultPanel() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 10));

        // ---- Top header card with Back pill ----
        JPanel topCard = GuiTheme.card();
        topCard.setLayout(new BoxLayout(topCard, BoxLayout.Y_AXIS));

        JPanel topBar = new JPanel(new BorderLayout(10, 0));
        topBar.setOpaque(false);
        topBar.setAlignmentX(LEFT_ALIGNMENT);
        JButton backPill = GuiTheme.macaronButton("<  Back", GuiTheme.ButtonTone.NEUTRAL);
        backPill.setPreferredSize(new Dimension(98, 34));
        backPill.addActionListener(e -> {
            if (onBackAction != null) {
                onBackAction.run();
            }
        });
        topBar.add(backPill, BorderLayout.WEST);

        headerTitle.setFont(GuiTheme.TITLE_FONT);
        headerTitle.setForeground(GuiTheme.TEXT_DARK);
        topBar.add(headerTitle, BorderLayout.CENTER);
        topCard.add(topBar);
        topCard.add(Box.createVerticalStrut(6));

        metaLabel.setFont(GuiTheme.BODY_FONT);
        metaLabel.setForeground(GuiTheme.TEXT_MUTED);
        metaLabel.setAlignmentX(LEFT_ALIGNMENT);
        topCard.add(metaLabel);

        demoBanner.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.BOLD, 13));
        demoBanner.setForeground(GuiTheme.WARNING);
        demoBanner.setBackground(GuiTheme.WARNING_LIGHT);
        demoBanner.setOpaque(true);
        demoBanner.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(GuiTheme.WARNING, 1, true),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        demoBanner.setAlignmentX(LEFT_ALIGNMENT);
        demoBanner.setVisible(false);
        topCard.add(Box.createVerticalStrut(8));
        topCard.add(demoBanner);

        add(topCard, BorderLayout.NORTH);

        // ---- Structured section cards ----
        sectionsContainer.setOpaque(false);
        sectionsContainer.setLayout(new BoxLayout(sectionsContainer, BoxLayout.Y_AXIS));
        add(sectionsContainer, BorderLayout.CENTER);

        // ---- Action buttons ----
        JPanel buttonPanel = new JPanel();
        buttonPanel.setOpaque(false);
        buttonPanel.setLayout(new BoxLayout(buttonPanel, BoxLayout.Y_AXIS));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 4));
        row1.setOpaque(false);
        saveButton.setPreferredSize(new Dimension(190, 38));
        historyButton.setPreferredSize(new Dimension(220, 38));
        row1.add(saveButton);
        row1.add(historyButton);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 4));
        row2.setOpaque(false);
        newAnalysisButton.setPreferredSize(new Dimension(170, 36));
        dashboardButton.setPreferredSize(new Dimension(180, 36));
        row2.add(newAnalysisButton);
        row2.add(dashboardButton);

        buttonPanel.add(row1);
        buttonPanel.add(row2);
        add(buttonPanel, BorderLayout.SOUTH);

        saveButton.addActionListener(e -> {
            if (onSaveAction != null) {
                onSaveAction.run();
            }
        });
        historyButton.addActionListener(e -> {
            if (onHistoryAction != null) {
                onHistoryAction.run();
            }
        });
        newAnalysisButton.addActionListener(e -> {
            if (onNewAnalysisAction != null) {
                onNewAnalysisAction.run();
            }
        });
        dashboardButton.addActionListener(e -> {
            if (onDashboardAction != null) {
                onDashboardAction.run();
            }
        });
    }

    public void setActions(Runnable onBack, Runnable onSave, Runnable onHistory,
                           Runnable onNewAnalysis, Runnable onDashboard) {
        this.onBackAction = onBack;
        this.onSaveAction = onSave;
        this.onHistoryAction = onHistory;
        this.onNewAnalysisAction = onNewAnalysis;
        this.onDashboardAction = onDashboard;
    }

    /** Populates all structured cards for a freshly generated AI assessment. */
    public void displayResult(TCMAssessmentResult result,
                              String patientDisplay,
                              String dateTime,
                              String patientInput,
                              BufferedImage previewImage) {
        headerTitle.setText("AI Assessment Results - " + result.getAssessmentType().getFullTitle());
        metaLabel.setText("Patient: " + patientDisplay + "   |   Date & Time: " + dateTime);

        if (result.isDemoMode()) {
            demoBanner.setText("DEMO / MOCK MODE: Simulated demonstration result (live AI API was not used).");
            demoBanner.setVisible(true);
        } else {
            demoBanner.setVisible(false);
        }

        sectionsContainer.removeAll();

        // Optional uploaded photo preview card
        if (previewImage != null) {
            JPanel imgCard = GuiTheme.card();
            imgCard.setLayout(new BorderLayout(0, 6));
            imgCard.add(GuiTheme.header("Submitted Photograph"), BorderLayout.NORTH);
            JLabel imgLabel = new JLabel(new ImageIcon(GuiTheme.scaleImageToFit(previewImage, 260, 170)), JLabel.CENTER);
            imgLabel.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
            imgCard.add(imgLabel, BorderLayout.CENTER);
            sectionsContainer.add(imgCard);
            sectionsContainer.add(Box.createVerticalStrut(10));
        }

        // Patient input / notes card if provided
        if (patientInput != null && !patientInput.trim().isEmpty() && !"-".equals(patientInput.trim())) {
            sectionsContainer.add(buildSectionCard(
                    "Your Reported Symptoms / Notes",
                    patientInput.trim(),
                    GuiTheme.CARD,
                    GuiTheme.BORDER,
                    GuiTheme.TEXT_DARK));
            sectionsContainer.add(Box.createVerticalStrut(10));
        }

        // 1. Observations / Symptom Summary
        sectionsContainer.add(buildSectionCard(
                result.getObservationsHeading(),
                result.getObservations(),
                GuiTheme.CARD,
                GuiTheme.BORDER,
                GuiTheme.TEXT_DARK));
        sectionsContainer.add(Box.createVerticalStrut(10));

        // 2. TCM Interpretation / Potential Concerns
        sectionsContainer.add(buildSectionCard(
                result.getInterpretationHeading(),
                result.getTcmInterpretation(),
                GuiTheme.CARD,
                GuiTheme.SAGE,
                GuiTheme.TEXT_DARK));
        sectionsContainer.add(Box.createVerticalStrut(10));

        // 3. Dietary Suggestions / Wound Care Guidance
        sectionsContainer.add(buildSectionCard(
                result.getDietaryHeading(),
                result.getDietarySuggestions(),
                GuiTheme.CARD,
                GuiTheme.BORDER,
                GuiTheme.TEXT_DARK));
        sectionsContainer.add(Box.createVerticalStrut(10));

        // 4. Lifestyle Recommendations / Things to Avoid
        sectionsContainer.add(buildSectionCard(
                result.getLifestyleHeading(),
                result.getLifestyleSuggestions(),
                GuiTheme.CARD,
                GuiTheme.BORDER,
                GuiTheme.TEXT_DARK));
        sectionsContainer.add(Box.createVerticalStrut(10));

        // 5. General Wellness Advice
        sectionsContainer.add(buildSectionCard(
                result.getWellnessHeading(),
                result.getWellnessRecommendations(),
                GuiTheme.CARD,
                GuiTheme.BORDER,
                GuiTheme.TEXT_DARK));
        sectionsContainer.add(Box.createVerticalStrut(10));

        // 6. Warning Signs & Medical Attention (Clinical Calm Terracotta reserved for urgent signs)
        sectionsContainer.add(buildSectionCard(
                "Warning Signs & When to Seek Medical Attention",
                result.getWarningSigns(),
                GuiTheme.ERROR_LIGHT,
                GuiTheme.ERROR,
                GuiTheme.ERROR));
        sectionsContainer.add(Box.createVerticalStrut(10));

        // 7. Medical Disclaimer (Soft Mist supporting surface, always visible)
        sectionsContainer.add(buildSectionCard(
                "Medical Disclaimer",
                result.getMedicalDisclaimer(),
                GuiTheme.PRIMARY_LIGHT,
                GuiTheme.BORDER,
                GuiTheme.PRIMARY_DARK));

        saveButton.setText("Save Assessment");
        saveButton.setEnabled(true);

        sectionsContainer.revalidate();
        sectionsContainer.repaint();
    }

    /** Marks the Save button as already saved to prevent duplicate saves. */
    public void markSaved(String assessmentId) {
        saveButton.setText("Saved (" + assessmentId + ")");
        saveButton.setEnabled(false);
    }

    private static JPanel buildSectionCard(String title, String bodyText,
                                           Color bgColor, Color borderColor, Color titleColor) {
        JPanel card = new JPanel(new BorderLayout(0, 6));
        card.setBackground(bgColor);
        card.setOpaque(true);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderColor, 1, true),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        card.setMaximumSize(new Dimension(670, Integer.MAX_VALUE));

        JLabel heading = new JLabel(title);
        heading.setFont(GuiTheme.HEADER_FONT);
        heading.setForeground(titleColor);
        card.add(heading, BorderLayout.NORTH);

        JTextArea area = new JTextArea(bodyText);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setColumns(48);
        area.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.PLAIN, 13));
        area.setForeground(GuiTheme.TEXT_DARK);
        area.setBackground(bgColor);
        area.setBorder(null);
        card.add(area, BorderLayout.CENTER);

        return card;
    }
}
