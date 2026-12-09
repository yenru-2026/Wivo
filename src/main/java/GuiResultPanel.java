import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

/**
 * Shared text-result screen styled in the Clinical Calm Bento UI.
 *
 * Always displays a clearly visible top "< Back" pill AND a bottom "Back" pill
 * backed by GuiMain.goBackOr(backTarget), so users can return cleanly to the
 * exact screen they came from regardless of role or scroll position.
 * Uses no Java Collections.
 */
public class GuiResultPanel extends JPanel {

    private final GuiMain app;
    private final JLabel titleLabel = new JLabel("Results");
    private final JTextArea textArea = new JTextArea(14, 46);
    private String backTarget = GuiMain.WELCOME;

    public GuiResultPanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        add(Box.createVerticalStrut(6));
        add(GuiTheme.pageHeader(titleLabel,
                "Review the details below and return to your previous screen when ready",
                "<  Back", e -> app.goBackOr(backTarget)));
        add(Box.createVerticalStrut(12));

        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(0, 10));
        card.setPreferredSize(new Dimension(660, 380));
        card.setMaximumSize(new Dimension(680, 420));
        card.setAlignmentX(CENTER_ALIGNMENT);

        textArea.setEditable(false);
        textArea.setFont(GuiTheme.BODY_FONT);
        textArea.setForeground(GuiTheme.TEXT_DARK);
        textArea.setBackground(GuiTheme.BACKGROUND);
        textArea.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        JScrollPane scroll = new JScrollPane(textArea);
        scroll.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        card.add(scroll, BorderLayout.CENTER);
        add(card);

        add(Box.createVerticalStrut(14));

        JPanel nav = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        nav.setOpaque(false);
        nav.setMaximumSize(new Dimension(680, 46));
        JButton back = GuiTheme.pillButton(
                "<  Return to Previous Page", GuiTheme.CARD, GuiTheme.TEXT_DARK, GuiTheme.BORDER);
        back.addActionListener(e -> app.goBackOr(backTarget));
        nav.add(back);
        add(nav);

        add(Box.createVerticalGlue());
    }

    /** Fills the page: title, result text (from the controller) and fallback backTarget. */
    public void display(String title, String text, String backTarget) {
        this.backTarget = backTarget;
        titleLabel.setText(title == null || title.isEmpty() ? "Results" : title);
        textArea.setText(text == null || text.isEmpty() ? "No records to display." : text);
        textArea.setCaretPosition(0);
    }
}
