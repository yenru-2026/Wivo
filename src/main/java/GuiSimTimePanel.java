import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * Simulated Time Setting screen styled in the Clinical Calm Bento UI.
 * Lets users adjust the simulated day and time, persists via controller,
 * shows due alarms, and returns cleanly via GuiMain.goBackOr(WELCOME).
 */
public class GuiSimTimePanel extends JPanel {

    private final GuiMain app;

    private final JLabel simTimePill = GuiTheme.pillBadge(
            "Current: MON 08:00", new Color(0xE1, 0xF0, 0xEF), GuiTheme.PRIMARY);
    private final JComboBox<String> dayBox = new JComboBox<>(AlarmSchedule.DAYS);
    private final JComboBox<String> timeBox = new JComboBox<>(buildTimes());

    public GuiSimTimePanel(GuiMain app) {
        this.app = app;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        add(Box.createVerticalStrut(6));
        add(GuiTheme.pageHeader("Simulated Time Setting",
                "Adjust the simulated pill box clock to test alarms and dose windows",
                "<  Back", e -> app.goBackOr(GuiMain.WELCOME)));
        add(Box.createVerticalStrut(20));

        JPanel card = GuiTheme.card();
        card.setPreferredSize(new Dimension(440, 210));
        card.setMaximumSize(new Dimension(460, 230));
        card.setAlignmentX(CENTER_ALIGNMENT);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        simTimePill.setAlignmentX(CENTER_ALIGNMENT);
        card.add(simTimePill);
        card.add(Box.createVerticalStrut(18));

        dayBox.setFont(GuiTheme.BODY_FONT);
        dayBox.setBackground(GuiTheme.CARD);
        dayBox.setForeground(GuiTheme.TEXT_DARK);
        timeBox.setFont(GuiTheme.BODY_FONT);
        timeBox.setBackground(GuiTheme.CARD);
        timeBox.setForeground(GuiTheme.TEXT_DARK);

        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        row.setOpaque(false);
        row.add(GuiTheme.label("Day:"));
        row.add(dayBox);
        row.add(Box.createHorizontalStrut(10));
        row.add(GuiTheme.label("Time:"));
        row.add(timeBox);
        card.add(row);
        card.add(Box.createVerticalStrut(20));

        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        buttonRow.setOpaque(false);
        JButton set = GuiTheme.macaronButton("Set Simulated Time", GuiTheme.ButtonTone.LIGHT_LAVENDER);
        set.setPreferredSize(new Dimension(200, 38));
        set.addActionListener(e -> setSimulatedTime());
        buttonRow.add(set);
        card.add(buttonRow);

        add(card);
        add(Box.createVerticalStrut(14));

        JPanel nav = new JPanel(new FlowLayout(FlowLayout.CENTER));
        nav.setOpaque(false);
        nav.setMaximumSize(new Dimension(460, 46));
        JButton back = GuiTheme.pillButton(
                "<  Return to Welcome", GuiTheme.CARD, GuiTheme.TEXT_DARK, GuiTheme.BORDER);
        back.addActionListener(e -> app.goBackOr(GuiMain.WELCOME));
        nav.add(back);
        add(nav);

        add(Box.createVerticalGlue());
    }

    /** Called by GuiMain whenever this screen is shown. */
    public void refresh() {
        simTimePill.setText("Current simulated time: "
                + app.getController().getCurrentDay() + "  "
                + app.getController().getCurrentTime());
        dayBox.setSelectedItem(app.getController().getCurrentDay());
        timeBox.setSelectedItem(app.getController().getCurrentTime());
    }

    private void setSimulatedTime() {
        try {
            String day = (String) dayBox.getSelectedItem();
            String time = (String) timeBox.getSelectedItem();
            app.getController().setSimulatedTime(day, time);
            app.refreshClock();
            refresh();

            String alarms = app.getController().getDueAlarmText();
            if (alarms != null && !alarms.isEmpty()) {
                app.showResult("Alarms due at " + day + " " + time, alarms, GuiMain.SIMTIME);
            } else {
                GuiDialog.showSuccess(this, "Simulated Time Updated",
                        "Time set to " + day + " " + time + ". No dose is due right now.");
            }
        } catch (InvalidInputException e) {
            GuiDialog.showError(this, "Simulated Time", e.getMessage());
        }
    }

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
