import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;

/**
 * Simulated day/time screen + missed-dose simulation (GUI phase, Member 1).
 *
 * Backend calls used (all existing, unmodified):
 *   controller.setSimulatedTime(day, time)  -> may throw InvalidInputException
 *   controller.getDueAlarmText()            -> alarm text for doses now due
 *   controller.markMissedDoses()            -> marks overdue unconfirmed doses MISSED
 *   controller.getCurrentDay/Time/Date()    -> shown in the status strip
 */
public class GuiClockPanel extends JPanel {

    private static final String[] DAYS = AlarmSchedule.DAYS;
    private static final String[] TIMES = buildTimes();

    private final GuiMain app;
    private final JComboBox<String> dayBox = new JComboBox<>(DAYS);
    private final JComboBox<String> timeBox = new JComboBox<>(TIMES);
    private final JLabel errorLabel = new JLabel(" ", JLabel.CENTER);
    private final JLabel alarmLabel = new JLabel("No dose is currently due.", JLabel.CENTER);

    public GuiClockPanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        JLabel title = GuiTheme.title("Simulated day & time");
        title.setAlignmentX(CENTER_ALIGNMENT);
        add(Box.createVerticalStrut(20));
        add(title);
        add(Box.createVerticalStrut(4));
        JLabel sub = GuiTheme.hint("Move the pill box's clock to test alarms and missed doses");
        sub.setAlignmentX(CENTER_ALIGNMENT);
        add(sub);
        add(Box.createVerticalStrut(14));

        // ---- clock card ----
        JPanel card = GuiTheme.card(420, 230);
        card.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        dayBox.setFont(GuiTheme.BODY_FONT);
        timeBox.setFont(GuiTheme.BODY_FONT);
        gbc.gridx = 0; gbc.gridy = 0; card.add(GuiTheme.label("Day"), gbc);
        gbc.gridx = 1; gbc.gridy = 0; card.add(dayBox, gbc);
        gbc.gridx = 0; gbc.gridy = 1; card.add(GuiTheme.label("Time"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; card.add(timeBox, gbc);

        errorLabel.setFont(GuiTheme.SMALL_FONT);
        errorLabel.setForeground(GuiTheme.ERROR);
        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 2;
        card.add(errorLabel, gbc);

        // pre-select the current simulated values so the user sees the live clock
        dayBox.setSelectedItem(app.getController().getCurrentDay());
        timeBox.setSelectedItem(app.getController().getCurrentTime());
        add(card);

        add(Box.createVerticalStrut(14));

        // ---- action buttons ----
        JButton setTime = GuiTheme.primaryButton("Set time");
        setTime.addActionListener(e -> doSetTime());
        JButton simulate = GuiTheme.secondaryButton("Simulate missed doses");
        simulate.addActionListener(e -> doMissedDoses());
        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        buttons.add(setTime);
        buttons.add(Box.createHorizontalStrut(12));
        buttons.add(simulate);
        add(buttons);

        add(Box.createVerticalStrut(14));

        // ---- alarm result box ----
        JPanel alarmCard = new JPanel();
        alarmCard.setLayout(new BoxLayout(alarmCard, BoxLayout.Y_AXIS));
        alarmCard.setBackground(GuiTheme.PRIMARY_LIGHT);
        alarmCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(GuiTheme.PRIMARY, 1, true),
                BorderFactory.createEmptyBorder(10, 14, 10, 14)));
        alarmLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        alarmLabel.setForeground(GuiTheme.PRIMARY_DARK);
        alarmLabel.setAlignmentX(CENTER_ALIGNMENT);
        alarmCard.add(alarmLabel);
        alarmCard.setMaximumSize(new Dimension(420, 160));
        add(alarmCard);

        JButton back = GuiTheme.secondaryButton("Back to menu");
        back.addActionListener(e -> app.showScreen(GuiMain.WELCOME));
        add(Box.createVerticalStrut(12));
        add(back);
        add(Box.createVerticalGlue());
    }

    /** Sets the simulated clock, then shows any alarms that become due. */
    private void doSetTime() {
        String day = (String) dayBox.getSelectedItem();
        String time = (String) timeBox.getSelectedItem();
        try {
            app.getController().setSimulatedTime(day, time);
            app.refreshClock();
            errorLabel.setText(" ");
            String alarms = app.getController().getDueAlarmText();
            if (alarms == null || alarms.isEmpty()) {
                alarmLabel.setText("Time set to " + day + " " + time + ". No dose is due right now.");
            } else {
                alarmLabel.setText("<html><div style='text-align:center; padding:4px;'>"
                        + htmlEscape(alarms).replace("\n", "<br>") + "</div></html>");
            }
        } catch (InvalidInputException e) {
            errorLabel.setText(e.getMessage());
        }
    }

    /** Runs the missed-dose simulation and shows the backend's result text. */
    private void doMissedDoses() {
        String result = app.getController().markMissedDoses();
        JOptionPane.showMessageDialog(this, result, "Missed-dose simulation",
                result.startsWith("No missed doses") ? JOptionPane.INFORMATION_MESSAGE
                                                     : JOptionPane.WARNING_MESSAGE);
        // Missed doses may have raised alarms to caregivers - refresh the strip date
        app.refreshClock();
    }

    // ---------- helpers ----------

    /** All valid HH:mm values in 15-minute steps (dropdown items). */
    private static String[] buildTimes() {
        java.util.ArrayList<String> list = new java.util.ArrayList<>();
        for (int h = 0; h < 24; h++) {
            for (int m = 0; m < 60; m += 15) {
                list.add(String.format("%02d:%02d", h, m));
            }
            if (h == 23) {
                list.add("23:59");
            }
        }
        return list.toArray(new String[0]);
    }

    private static String htmlEscape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
