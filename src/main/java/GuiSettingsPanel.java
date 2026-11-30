import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;

/**
 * Settings / administration page (GUI phase, Member 3 - caregiver section).
 *
 * Holds administrator actions; currently "Reset application data", which
 * calls controller.resetApplicationData() after a confirmation dialog.
 * Pure presentation - the reset logic lives in the controller + FileManager.
 */
public class GuiSettingsPanel extends JPanel {

    private final GuiMain app;

    public GuiSettingsPanel(GuiMain app) {
        this.app = app;
        setOpaque(false);

        // ---- column: heading + buttons, centred both ways ----
        setLayout(new GridBagLayout());

        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));

        JLabel title = GuiTheme.title("Settings");
        title.setAlignmentX(CENTER_ALIGNMENT);
        column.add(title);
        column.add(Box.createVerticalStrut(24));

        column.add(GuiTheme.menuButton("Reset application data", e -> resetData()));
        column.add(Box.createVerticalStrut(12));
        JButton back = GuiTheme.secondaryButton("Back");
        back.addActionListener(e -> app.showScreen(GuiMain.CAREGIVER));
        column.add(back);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0; gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.CENTER;
        add(column, gbc);
    }

    /** Confirms, then delegates the reset to the controller. */
    private void resetData() {
        int confirm = JOptionPane.showConfirmDialog(this,
                "This will PERMANENTLY clear all application records:\n"
                + "  - registered users (patients and caregivers)\n"
                + "  - medicines and medicine stock\n"
                + "  - dose logs and caregiver alerts\n"
                + "  - the simulated time (back to MON 08:00)\n\n"
                + "This cannot be undone. Continue?",
                "Reset application data", JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        app.getController().resetApplicationData();
        app.refreshClock();
        JOptionPane.showMessageDialog(this,
                "All application data has been reset.\n"
                + "You have been logged out - new accounts can be registered now.",
                "Reset complete", JOptionPane.INFORMATION_MESSAGE);
        app.logout();
    }
}
