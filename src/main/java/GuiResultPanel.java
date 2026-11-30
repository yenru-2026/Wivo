import java.awt.BorderLayout;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

/**
 * Generic result page (GUI phase).
 *
 * Displays the text produced by a controller call (schedule, history, stock,
 * alerts, dose log, AI tips...) on its own screen instead of a shared empty
 * box on the menu. display(title, text, backTarget) fills it in and GuiMain
 * shows this card; the Back button returns to the calling screen.
 * Pure presentation - the text always comes from existing controller methods.
 */
public class GuiResultPanel extends JPanel {

    private final GuiMain app;
    private final JLabel titleLabel = new JLabel(" ", JLabel.CENTER);
    private final JTextArea textArea = new JTextArea(16, 42);
    private String backTarget = GuiMain.WELCOME;

    public GuiResultPanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        titleLabel.setFont(GuiTheme.TITLE_FONT);
        titleLabel.setForeground(GuiTheme.TEXT_DARK);
        titleLabel.setAlignmentX(CENTER_ALIGNMENT);
        add(Box.createVerticalStrut(18));
        add(titleLabel);
        add(Box.createVerticalStrut(12));

        JPanel card = GuiTheme.card(480, 330);
        card.setLayout(new BorderLayout());
        textArea.setEditable(false);
        textArea.setFont(GuiTheme.BODY_FONT);
        textArea.setBackground(GuiTheme.BACKGROUND);
        textArea.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        JScrollPane scroll = new JScrollPane(textArea);
        scroll.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        card.add(scroll, BorderLayout.CENTER);
        add(card);

        add(Box.createVerticalStrut(14));

        JPanel nav = new JPanel();
        nav.setOpaque(false);
        JButton back = GuiTheme.secondaryButton("Back");
        back.addActionListener(e -> app.showScreen(backTarget == null ? GuiMain.WELCOME : backTarget));
        nav.add(back);
        add(nav);

        add(Box.createVerticalGlue());
    }

    /** Fills the page: title, result text (from the controller) and where Back goes. */
    public void display(String title, String text, String backTarget) {
        this.backTarget = backTarget;
        titleLabel.setText(title);
        textArea.setText(text == null || text.isEmpty() ? "(no data to display)" : text);
        textArea.setCaretPosition(0);
    }
}
