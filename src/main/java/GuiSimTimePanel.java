import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * Simulated Time Setting screen (GUI phase, Member 1).
 *
 * A separate testing screen for the assignment, reachable from the Welcome
 * page without logging in. Shows the current simulated day/time and lets
 * the user set day + time. Calls the existing controller.setSimulatedTime()
 * (which validates, applies and persists the clock via settings.txt); the
 * clock strip and this screen's label refresh immediately, and both
 * dashboards show the new time when re-entered. After a successful change,
 * any alarms that became due are shown (same backend call as the console's
 * time-setting menu: getDueAlarmText). Back returns to Welcome.
 */
public class GuiSimTimePanel extends JPanel {

    private final GuiMain app;

    private final JLabel simTimeLabel = new JLabel(" ", JLabel.CENTER);
    private final JComboBox<String> dayBox = new JComboBox<>(AlarmSchedule.DAYS);
    private final JComboBox<String> timeBox = new JComboBox<>(buildTimes());

    public GuiSimTimePanel(GuiMain app) {
        this.app = app;
        setOpaque(false);

        // ---- column: heading + current time + controls, centred both ways ----
        setLayout(new GridBagLayout());

        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));

        JLabel title = GuiTheme.title("Simulated Time Setting");
        title.setAlignmentX(CENTER_ALIGNMENT);
        column.add(title);
        column.add(Box.createVerticalStrut(16));

        simTimeLabel.setFont(GuiTheme.BODY_FONT);
        simTimeLabel.setForeground(GuiTheme.TEXT_MUTED);
        simTimeLabel.setAlignmentX(CENTER_ALIGNMENT);
        column.add(simTimeLabel);
        column.add(Box.createVerticalStrut(20));

        // ---- white card with day/time controls ----
        JPanel card = GuiTheme.card(330, 130);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        for (JComboBox<String> box : new JComboBox[]{dayBox, timeBox}) {
            box.setFont(GuiTheme.BODY_FONT);
            box.setBackground(GuiTheme.CARD);
            box.setForeground(GuiTheme.TEXT_DARK);
        }

        JPanel row = new JPanel();
        row.setOpaque(false);
        row.add(GuiTheme.label("Day"));
        row.add(dayBox);
        row.add(Box.createHorizontalStrut(12));
        row.add(GuiTheme.label("Time"));
        row.add(timeBox);
        card.add(row);
        card.add(Box.createVerticalStrut(14));

        JPanel buttonRow = new JPanel();
        buttonRow.setOpaque(false);
        JButton set = GuiTheme.menuButton("Set simulated time", e -> setSimulatedTime());
        buttonRow.add(set);
        card.add(buttonRow);

        column.add(card);
        column.add(Box.createVerticalStrut(18));

        // ---- Back to the Welcome page ----
        JButton back = GuiTheme.secondaryButton("Back");
        back.setPreferredSize(new Dimension(110, 30));
        back.addActionListener(e -> app.showScreen(GuiMain.WELCOME));
        column.add(back);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0; gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.CENTER;
        add(column, gbc);
    }

    /** Called by GuiMain whenever this screen is shown: refresh the display. */
    public void refresh() {
        simTimeLabel.setText("Current simulated time: "
                + app.getController().getCurrentDay() + " "
                + app.getController().getCurrentTime());
        dayBox.setSelectedItem(app.getController().getCurrentDay());
        timeBox.setSelectedItem(app.getController().getCurrentTime());
    }

    /** Applies the selected day/time via the controller, then refreshes. */
    private void setSimulatedTime() {
        try {
            String day = (String) dayBox.getSelectedItem();
            String time = (String) timeBox.getSelectedItem();
            app.getController().setSimulatedTime(day, time);   // validates + persists
            app.refreshClock();                                 // bottom strip
            refresh();                                          // this screen

            // Show any alarms that became due at the new time (same backend
            // call the console's time-setting menu uses).
            String alarms = app.getController().getDueAlarmText();
            if (alarms != null && !alarms.isEmpty()) {
                app.showResult("Alarms due at " + day + " " + time, alarms, GuiMain.SIMTIME);
            } else {
                javax.swing.JOptionPane.showMessageDialog(this,
                        "Time set to " + day + " " + time + ". No dose is due right now.",
                        "Simulated time", javax.swing.JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (InvalidInputException e) {
            javax.swing.JOptionPane.showMessageDialog(this, e.getMessage(),
                    "Simulated time", javax.swing.JOptionPane.ERROR_MESSAGE);
        }
    }

    /** All valid HH:mm values in 15-minute steps (dropdown items). */
    private static String[] buildTimes() {
        String[] times = new String[97];
        int t = 0;
        for (int h = 0; h < 24; h++) {
            for (int m = 0; m < 60 && t < 96; m += 15) {
                times[t++] = String.format("%02d:%02d", h, m);
            }
        }
        times[96] = "23:59";
        return times;
    }
}
