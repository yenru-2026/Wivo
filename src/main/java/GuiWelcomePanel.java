import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * Welcome / start screen (GUI phase, Member 1).
 * Four entry points mirroring the console start menu:
 *   Login, Register account, Set simulated day & time, Missed-dose simulation.
 * Pure navigation - it only switches cards in GuiMain; all logic lives in
 * the backend controllers reached from the other screens.
 */
public class GuiWelcomePanel extends JPanel {

    private final GuiMain app;

    public GuiWelcomePanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        // ---- heading block ----
        JLabel hello = GuiTheme.title("Welcome to your Smart Pill Box");
        hello.setAlignmentX(CENTER_ALIGNMENT);
        JLabel sub = GuiTheme.hint("Helping you take the right medicine, at the right time.");
        sub.setAlignmentX(CENTER_ALIGNMENT);
        add(Box.createVerticalStrut(28));
        add(hello);
        add(Box.createVerticalStrut(6));
        add(sub);
        add(Box.createVerticalStrut(26));

        // ---- action card ----
        JPanel card = GuiTheme.card(420, 320);
        card.setLayout(new GridLayout(4, 1, 0, 14));
        card.add(menuButton("Log in", GuiMain.LOGIN, "Sign in as a patient or caregiver"));
        card.add(menuButton("Register caregiver account", GuiMain.REGISTER, "Create a new caregiver account"));
        card.add(menuButton("Set simulated day & time", GuiMain.CLOCK, "Move the simulated clock of the pill box"));
        card.add(menuButton("Simulate missed doses", GuiMain.CLOCK, "Mark today's unconfirmed doses as MISSED"));
        add(card);

        add(Box.createVerticalGlue());

        // ---- footer ----
        JLabel foot = GuiTheme.hint("Demo accounts: P001/1234 (patient) or C001/1234 (caregiver)");
        foot.setAlignmentX(CENTER_ALIGNMENT);
        add(foot);
        add(Box.createVerticalStrut(10));
    }

    /** One big menu row: main button + one-line description underneath. */
    private JPanel menuButton(String text, final String target, String description) {
        JButton b = GuiTheme.primaryButton(text);
        b.setPreferredSize(new Dimension(360, 44));
        b.setMaximumSize(new Dimension(400, 44));
        b.addActionListener(e -> app.showScreen(target));
        b.setAlignmentX(CENTER_ALIGNMENT);

        JLabel d = GuiTheme.hint(description);
        d.setAlignmentX(CENTER_ALIGNMENT);

        JPanel row = new JPanel();
        row.setLayout(new BoxLayout(row, BoxLayout.Y_AXIS));
        row.setOpaque(false);
        row.add(b);
        row.add(d);
        return row;
    }
}
