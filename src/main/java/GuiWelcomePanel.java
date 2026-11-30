import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * Welcome / start screen (GUI phase, Member 1).
 * Entry points: login (patient or caregiver) and caregiver registration.
 * Simulated-time functions are part of the caregiver dashboard.
 * Pure navigation - it only switches cards in GuiMain.
 *
 * The choice buttons sit directly on the warm cream background (no white
 * card), stacked vertically and centred both ways, using the shared
 * 200x36 GuiTheme.menuButton standard from the dashboards.
 */
public class GuiWelcomePanel extends JPanel {

    private final GuiMain app;

    public GuiWelcomePanel(GuiMain app) {
        this.app = app;
        setOpaque(false);

        // ---- column: heading + button group, centred both ways ----
        setLayout(new GridBagLayout());

        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));

        JLabel hello = GuiTheme.title("Welcome to your Smart Pill Box");
        hello.setAlignmentX(CENTER_ALIGNMENT);
        column.add(hello);
        column.add(Box.createVerticalStrut(24));

        column.add(GuiTheme.menuButton("Log in", e -> app.showScreen(GuiMain.LOGIN)));
        column.add(Box.createVerticalStrut(12));
        column.add(GuiTheme.menuButton("Register caregiver account",
                e -> app.showScreen(GuiMain.REGISTER)));

        column.add(Box.createVerticalStrut(18));
        JLabel foot = GuiTheme.hint("Demo accounts: P001/1234 (patient) or C001/1234 (caregiver)");
        foot.setAlignmentX(CENTER_ALIGNMENT);
        column.add(foot);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0; gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.CENTER;
        add(column, gbc);
    }
}
