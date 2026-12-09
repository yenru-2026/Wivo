import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;

/**
 * Patient dashboard styled in the Soft Minimalist Bento UI ("Clinical Calm") design.
 *
 * Preserves 100% of Wivo's existing patient features and controller bindings
 * (confirmDose, skipDose, getHistoryText, pressEmergency, alarm mode,
 * getHabitTipsText, health image history, and AI TCM Health Assistant) while
 * presenting them in modular 20px Bento cards:
 *   - Greeting & quick-action pill controls
 *   - 7-Day Pill Box Compartments selector strip
 *   - Today's Rhythm circular adherence progress ring
 *   - Itemized Scheduled Compartments with inline Mark Taken & Skip controls
 *   - Inline AI Habit Companion card
 *   - Compartment Stock progress bars
 *
 * Uses plain arrays and counters only (zero Java Collections).
 */
public class GuiPatientPanel extends JPanel {

    private static final String[] DAY_LABELS = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
    private static final String[] MONTH_LABELS = {
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    };
    private static final String[] CATEGORIES = {
            "Chronic Care", "Heart & BP", "Cholesterol", "Supplements"
    };
    private static final int CONTENT_MAX_W = 680;

    private final GuiMain app;
    private Patient patient;
    private String selectedDay = "MON";
    private String selectedCategory = null; // null = All Categories

    // ---- Top greeting & pill controls ----
    private final JLabel greetingLabel = new JLabel("Welcome");
    private final JButton alarmPillBtn = GuiTheme.macaronButton(
            "Alarm: LOUD", GuiTheme.ButtonTone.LIGHT_LAVENDER);

    // ---- Card 1: 7-Day Pill Box Compartments ----
    private final JLabel todayDatePill = GuiTheme.pillBadge(
            "Today", new Color(0xE1, 0xF0, 0xEF), GuiTheme.PRIMARY);
    private final JPanel weekGrid = new JPanel(new GridLayout(1, 7, 8, 0));

    // ---- Card 2: Today's Rhythm ----
    private final JLabel percentLabel = new JLabel("0%");
    private final JLabel completedCountLabel = new JLabel("0 of 0 doses completed");
    private final JPanel nextDoseHolder = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    private final JPanel ringHolder = new JPanel(new BorderLayout());

    // ---- Card 3: Scheduled Compartments ----
    private final JLabel compartmentsTitle = GuiTheme.header("Scheduled Compartments");
    private final JLabel compartmentsSub = GuiTheme.hint("Record each dose as Taken, Skipped, or Missed");
    private final JPanel compartmentListPanel = new JPanel();

    // ---- Card 3b: By Category (click to filter) ----
    private final JLabel categoryFilterHint = GuiTheme.hint("Click to filter");
    private final JPanel categoryListPanel = new JPanel();

    // ---- Card 4: AI Habit Companion ----
    private final JButton newTipBtn = GuiTheme.macaronButton(
            "New Tip", GuiTheme.ButtonTone.PALE_YELLOW);
    private final JTextArea habitTipArea = new JTextArea(
            "Click \"New Tip\" to receive a personalised AI medication habit suggestion based on your recent routine.");

    // ---- Card 5: Compartment Stock ----
    private final JPanel stockListPanel = new JPanel();

    public GuiPatientPanel(GuiMain app) {
        this.app = app;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        add(Box.createVerticalStrut(6));
        add(buildTopHeaderSection());
        add(Box.createVerticalStrut(12));
        add(buildQuickNavPills());
        add(Box.createVerticalStrut(14));
        add(buildWeekCompartmentsCard());
        add(Box.createVerticalStrut(14));
        add(buildRhythmCard());
        add(Box.createVerticalStrut(14));
        add(buildScheduledCompartmentsCard());
        add(Box.createVerticalStrut(14));
        add(buildByCategoryCard());
        add(Box.createVerticalStrut(14));
        add(buildHabitCompanionCard());
        add(Box.createVerticalStrut(14));
        add(buildStockCard());
        add(Box.createVerticalStrut(16));
        add(Box.createVerticalGlue());
    }

    // ==================== BENTO SECTION BUILDERS ====================

    private JPanel buildTopHeaderSection() {
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setMaximumSize(new Dimension(CONTENT_MAX_W, 92));
        box.setAlignmentX(CENTER_ALIGNMENT);

        greetingLabel.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.PLAIN, 14));
        greetingLabel.setForeground(GuiTheme.TEXT_MUTED);
        greetingLabel.setAlignmentX(LEFT_ALIGNMENT);
        box.add(greetingLabel);
        box.add(Box.createVerticalStrut(8));

        JPanel pillBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        pillBar.setOpaque(false);
        pillBar.setAlignmentX(LEFT_ALIGNMENT);

        alarmPillBtn.setPreferredSize(new Dimension(132, 34));
        alarmPillBtn.addActionListener(e -> changeAlarmMode());

        JButton emergencyBtn = GuiTheme.macaronButton(
                "Emergency Alert", GuiTheme.ButtonTone.DUSTY_PINK);
        emergencyBtn.setPreferredSize(new Dimension(145, 34));
        emergencyBtn.addActionListener(e -> emergency());

        JButton logoutBtn = GuiTheme.macaronButton("Logout", GuiTheme.ButtonTone.NEUTRAL);
        logoutBtn.setPreferredSize(new Dimension(92, 34));
        logoutBtn.addActionListener(e -> app.logout());

        pillBar.add(alarmPillBtn);
        pillBar.add(emergencyBtn);
        pillBar.add(logoutBtn);
        box.add(pillBar);
        return box;
    }

    private JPanel buildQuickNavPills() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(CONTENT_MAX_W, 48));
        row.setAlignmentX(CENTER_ALIGNMENT);

        JButton tcmPill = GuiTheme.macaronButton(
                "AI TCM Assistant", GuiTheme.ButtonTone.LIGHT_SAGE);
        tcmPill.setPreferredSize(new Dimension(146, 36));
        tcmPill.addActionListener(e -> openTCMAssistant());

        JButton historyPill = GuiTheme.macaronButton(
                "Dose History", GuiTheme.ButtonTone.PASTEL_BLUE);
        historyPill.setPreferredSize(new Dimension(112, 36));
        historyPill.addActionListener(e -> showHistory());

        JButton healthImgPill = GuiTheme.macaronButton(
                "Health Images", GuiTheme.ButtonTone.SOFT_TEAL);
        healthImgPill.setPreferredSize(new Dimension(126, 36));
        healthImgPill.addActionListener(e -> openHealthHistory());

        JButton batchConfirmPill = GuiTheme.macaronButton(
                "Confirm Due", GuiTheme.ButtonTone.SAGE_GREEN);
        batchConfirmPill.setPreferredSize(new Dimension(112, 36));
        batchConfirmPill.addActionListener(e -> confirmDose());

        JButton batchSkipPill = GuiTheme.macaronButton(
                "Skip Due", GuiTheme.ButtonTone.SOFT_PEACH);
        batchSkipPill.setPreferredSize(new Dimension(92, 36));
        batchSkipPill.addActionListener(e -> skipDose());

        row.add(tcmPill);
        row.add(historyPill);
        row.add(healthImgPill);
        row.add(batchConfirmPill);
        row.add(batchSkipPill);
        return row;
    }

    private JPanel buildWeekCompartmentsCard() {
        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(0, 14));
        card.setMaximumSize(new Dimension(CONTENT_MAX_W, 185));
        card.setAlignmentX(CENTER_ALIGNMENT);

        JPanel head = new JPanel(new BorderLayout(8, 0));
        head.setOpaque(false);

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel t = GuiTheme.header("7-Day Pill Box Compartments");
        JLabel s = GuiTheme.hint("Select a day to inspect scheduled medications");
        t.setAlignmentX(LEFT_ALIGNMENT);
        s.setAlignmentX(LEFT_ALIGNMENT);
        titles.add(t);
        titles.add(Box.createVerticalStrut(2));
        titles.add(s);

        JPanel pillWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 2));
        pillWrap.setOpaque(false);
        pillWrap.add(todayDatePill);

        head.add(titles, BorderLayout.WEST);
        head.add(pillWrap, BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);

        weekGrid.setOpaque(false);
        card.add(weekGrid, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildRhythmCard() {
        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(16, 0));
        card.setMaximumSize(new Dimension(CONTENT_MAX_W, 152));
        card.setAlignmentX(CENTER_ALIGNMENT);

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));

        JLabel eyebrow = new JLabel("TODAY'S RHYTHM");
        eyebrow.setFont(new Font(GuiTheme.SMALL_FONT.getName(), Font.BOLD, 11));
        eyebrow.setForeground(GuiTheme.TEXT_MUTED);
        eyebrow.setAlignmentX(LEFT_ALIGNMENT);

        JPanel pctRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        pctRow.setOpaque(false);
        pctRow.setAlignmentX(LEFT_ALIGNMENT);
        percentLabel.setFont(new Font(GuiTheme.TITLE_FONT.getName(), Font.BOLD, 30));
        percentLabel.setForeground(GuiTheme.TEXT_DARK);
        JLabel takenWord = new JLabel("taken");
        takenWord.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.PLAIN, 14));
        takenWord.setForeground(GuiTheme.TEXT_MUTED);
        pctRow.add(percentLabel);
        pctRow.add(takenWord);

        completedCountLabel.setFont(GuiTheme.BODY_FONT);
        completedCountLabel.setForeground(GuiTheme.TEXT_MUTED);
        completedCountLabel.setAlignmentX(LEFT_ALIGNMENT);

        nextDoseHolder.setOpaque(false);
        nextDoseHolder.setAlignmentX(LEFT_ALIGNMENT);

        left.add(eyebrow);
        left.add(Box.createVerticalStrut(4));
        left.add(pctRow);
        left.add(Box.createVerticalStrut(2));
        left.add(completedCountLabel);
        left.add(Box.createVerticalStrut(8));
        left.add(nextDoseHolder);

        ringHolder.setOpaque(false);
        card.add(left, BorderLayout.CENTER);
        card.add(ringHolder, BorderLayout.EAST);
        return card;
    }

    private JPanel buildScheduledCompartmentsCard() {
        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(0, 12));
        card.setMaximumSize(new Dimension(CONTENT_MAX_W, Integer.MAX_VALUE));
        card.setAlignmentX(CENTER_ALIGNMENT);

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        compartmentsTitle.setAlignmentX(LEFT_ALIGNMENT);
        compartmentsSub.setAlignmentX(LEFT_ALIGNMENT);
        header.add(compartmentsTitle);
        header.add(Box.createVerticalStrut(2));
        header.add(compartmentsSub);
        card.add(header, BorderLayout.NORTH);

        compartmentListPanel.setOpaque(false);
        compartmentListPanel.setLayout(new BoxLayout(compartmentListPanel, BoxLayout.Y_AXIS));
        card.add(compartmentListPanel, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildByCategoryCard() {
        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(0, 12));
        card.setMaximumSize(new Dimension(CONTENT_MAX_W, Integer.MAX_VALUE));
        card.setAlignmentX(CENTER_ALIGNMENT);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(GuiTheme.header("By Category"), BorderLayout.WEST);
        top.add(categoryFilterHint, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);

        categoryListPanel.setOpaque(false);
        categoryListPanel.setLayout(new BoxLayout(categoryListPanel, BoxLayout.Y_AXIS));
        card.add(categoryListPanel, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildHabitCompanionCard() {
        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(0, 10));
        card.setMaximumSize(new Dimension(CONTENT_MAX_W, 185));
        card.setAlignmentX(CENTER_ALIGNMENT);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(GuiTheme.header("AI Habit Companion"), BorderLayout.WEST);
        newTipBtn.setPreferredSize(new Dimension(102, 34));
        newTipBtn.addActionListener(e -> askHabitTipsInline());
        top.add(newTipBtn, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);

        habitTipArea.setEditable(false);
        habitTipArea.setLineWrap(true);
        habitTipArea.setWrapStyleWord(true);
        habitTipArea.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.PLAIN, 13));
        habitTipArea.setForeground(GuiTheme.TEXT_DARK);
        habitTipArea.setOpaque(false);
        habitTipArea.setBorder(null);
        card.add(habitTipArea, BorderLayout.CENTER);

        JPanel foot = new JPanel(new BorderLayout());
        foot.setOpaque(false);
        foot.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, GuiTheme.BORDER),
                BorderFactory.createEmptyBorder(8, 0, 0, 0)));
        foot.add(GuiTheme.hint("General habit tips only"), BorderLayout.WEST);
        foot.add(GuiTheme.hint("logs/ai_log.txt"), BorderLayout.EAST);
        card.add(foot, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildStockCard() {
        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(0, 12));
        card.setMaximumSize(new Dimension(CONTENT_MAX_W, Integer.MAX_VALUE));
        card.setAlignmentX(CENTER_ALIGNMENT);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(GuiTheme.header("Compartment Stock"), BorderLayout.WEST);
        top.add(GuiTheme.hint("Alert < " + Medication.LOW_STOCK_LIMIT), BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);

        stockListPanel.setOpaque(false);
        stockListPanel.setLayout(new BoxLayout(stockListPanel, BoxLayout.Y_AXIS));
        card.add(stockListPanel, BorderLayout.CENTER);
        return card;
    }

    // ==================== STATE REFRESH ====================

    /** Called by the login screen right after a successful patient login. */
    public void openFor(Patient p) {
        this.patient = p;
        this.selectedDay = app.getController().getCurrentDay();
        this.selectedCategory = null;
        habitTipArea.setText("Click \"New Tip\" to receive a personalised AI medication habit suggestion based on your recent routine.");
        refreshStatus();
    }

    /** Rebuilds all Bento cards from the live controller state for the logged-in patient. */
    public void refreshStatus() {
        if (patient == null) {
            return;
        }
        String currentDay = app.getController().getCurrentDay();
        String currentTime = app.getController().getCurrentTime();
        if (selectedDay == null || selectedDay.isEmpty()) {
            selectedDay = currentDay;
        }

        // Greeting & Alarm pill
        greetingLabel.setText(timeGreeting(currentTime) + ", " + patient.getName()
                + " (" + patient.getId() + ")  |  Alarm Mode: " + patient.getAlarmMode());
        alarmPillBtn.setText("Alarm: " + patient.getAlarmMode());

        // Simulated date pill (always English regardless of OS locale, zero Collections)
        LocalDate simDate = LocalDate.parse(app.getController().getSimulatedDate());
        int dowIdx = simDate.getDayOfWeek().getValue() - 1;
        int monIdx = simDate.getMonthValue() - 1;
        todayDatePill.setText(DAY_LABELS[dowIdx] + ", " + MONTH_LABELS[monIdx] + " " + simDate.getDayOfMonth());

        rebuildWeekStrip(currentDay);
        rebuildRhythmSummary(currentDay);
        rebuildScheduledCompartments(currentDay);
        rebuildByCategoryCard(currentDay);
        rebuildStockBars();

        revalidate();
        repaint();
    }

    private void rebuildWeekStrip(String currentDay) {
        weekGrid.removeAll();
        LocalDate monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        for (int i = 0; i < AlarmSchedule.DAYS.length; i++) {
            final String dayCode = AlarmSchedule.DAYS[i];
            String shortName = DAY_LABELS[i];
            String dayNum = String.valueOf(monday.plusDays(i).getDayOfMonth());
            int medCount = countMedicationsOnDay(dayCode);
            boolean isSelected = dayCode.equals(selectedDay);
            boolean isSimToday = dayCode.equals(currentDay);

            weekGrid.add(buildDayTile(dayCode, shortName, dayNum, medCount, isSelected, isSimToday));
        }
        weekGrid.revalidate();
        weekGrid.repaint();
    }

    private JPanel buildDayTile(String dayCode, String shortName, String dayNum,
                                int medCount, boolean selected, boolean isToday) {
        JPanel tile = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(selected ? GuiTheme.PRIMARY : GuiTheme.PRIMARY_LIGHT);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 16, 16));
                if (!selected) {
                    g2.setColor(isToday ? GuiTheme.PRIMARY : GuiTheme.BORDER);
                    g2.draw(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 16, 16));
                }
                // Schedule indicator dots along bottom
                int dots = Math.min(5, medCount);
                if (dots > 0) {
                    int spacing = 9;
                    int totalW = (dots - 1) * spacing + 5;
                    int sx = (getWidth() - totalW) / 2;
                    int sy = getHeight() - 14;
                    g2.setColor(selected ? Color.WHITE : GuiTheme.PRIMARY);
                    for (int d = 0; d < dots; d++) {
                        g2.fillOval(sx + d * spacing, sy, 5, 5);
                    }
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        tile.setOpaque(false);
        tile.setLayout(new BoxLayout(tile, BoxLayout.Y_AXIS));
        tile.setBorder(BorderFactory.createEmptyBorder(10, 6, 20, 6));
        tile.setPreferredSize(new Dimension(78, 86));
        tile.setCursor(new Cursor(Cursor.HAND_CURSOR));

        JLabel dayLbl = new JLabel(shortName, JLabel.CENTER);
        dayLbl.setFont(new Font(GuiTheme.SMALL_FONT.getName(), Font.PLAIN, 12));
        dayLbl.setForeground(selected ? Color.WHITE : GuiTheme.TEXT_MUTED);
        dayLbl.setAlignmentX(CENTER_ALIGNMENT);

        JLabel numLbl = new JLabel(dayNum, JLabel.CENTER);
        numLbl.setFont(new Font(GuiTheme.HEADER_FONT.getName(), Font.BOLD, 17));
        numLbl.setForeground(selected ? Color.WHITE : GuiTheme.TEXT_DARK);
        numLbl.setAlignmentX(CENTER_ALIGNMENT);

        tile.add(dayLbl);
        tile.add(Box.createVerticalStrut(2));
        tile.add(numLbl);

        tile.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                selectedDay = dayCode;
                refreshStatus();
            }
        });
        return tile;
    }

    private void rebuildRhythmSummary(String currentDay) {
        Medication[] todayMeds = app.getController().getTodayMedications(patient);
        int total = todayMeds.length;
        int taken = 0;
        Medication nextDue = null;

        for (int i = 0; i < total; i++) {
            String status = app.getController().getDoseStatus(patient, todayMeds[i]);
            if ("TAKEN".equals(status)) {
                taken++;
            } else if ("DUE".equals(status) && nextDue == null) {
                nextDue = todayMeds[i];
            }
        }
        int pct = (total == 0) ? 0 : (int) Math.round((100.0 * taken) / total);
        percentLabel.setText(pct + "%");
        completedCountLabel.setText(taken + " of " + total + " doses completed on " + currentDay);

        nextDoseHolder.removeAll();
        if (total == 0) {
            nextDoseHolder.add(GuiTheme.pillBadge(
                    "No doses scheduled today", GuiTheme.PRIMARY_LIGHT, GuiTheme.TEXT_MUTED));
        } else if (nextDue != null) {
            nextDoseHolder.add(GuiTheme.pillBadge(
                    "Next: " + nextDue.getTime() + " " + nextDue.getName(),
                    GuiTheme.WARNING_LIGHT, GuiTheme.WARNING));
        } else if (taken == total) {
            nextDoseHolder.add(GuiTheme.pillBadge(
                    "All scheduled doses completed", GuiTheme.SUCCESS_LIGHT, GuiTheme.SUCCESS));
        } else {
            nextDoseHolder.add(GuiTheme.pillBadge(
                    "No upcoming doses remaining today", GuiTheme.PRIMARY_LIGHT, GuiTheme.TEXT_MUTED));
        }

        ringHolder.removeAll();
        ringHolder.add(GuiTheme.progressRing(taken, total), BorderLayout.CENTER);
    }

    private void rebuildScheduledCompartments(String currentDay) {
        compartmentListPanel.removeAll();
        boolean viewingToday = selectedDay.equals(currentDay);
        String catLabel = (selectedCategory == null) ? "All Categories" : selectedCategory;
        compartmentsTitle.setText("Scheduled Compartments  -  " + catLabel
                + (viewingToday ? " (" + selectedDay + ")" : " (" + selectedDay + " Preview)"));
        compartmentsSub.setText(viewingToday
                ? "Record each dose as Taken, Skipped, or Missed"
                : "Viewing " + selectedDay + " schedule (switch to " + currentDay + " to record today's doses)");

        Medication[] dayMeds = getMedicationsForDay(selectedDay);
        Medication[] meds = filterMedicationsByCategory(dayMeds, selectedCategory);
        if (meds.length == 0) {
            JPanel emptyCard = GuiTheme.softSubCard();
            emptyCard.setLayout(new FlowLayout(FlowLayout.LEFT, 4, 4));
            emptyCard.add(GuiTheme.hint(selectedCategory == null
                    ? "No medicines scheduled for " + selectedDay + "."
                    : "No " + selectedCategory + " medicines scheduled for " + selectedDay + "."));
            compartmentListPanel.add(emptyCard);
        } else {
            for (int i = 0; i < meds.length; i++) {
                compartmentListPanel.add(buildMedicationSubCard(meds[i], viewingToday));
                if (i < meds.length - 1) {
                    compartmentListPanel.add(Box.createVerticalStrut(10));
                }
            }
        }
        compartmentListPanel.revalidate();
        compartmentListPanel.repaint();
    }

    private void rebuildByCategoryCard(String currentDay) {
        categoryListPanel.removeAll();
        boolean viewingToday = selectedDay.equals(currentDay);
        Medication[] dayMeds = getMedicationsForDay(selectedDay);

        categoryFilterHint.setText(selectedCategory == null
                ? "Click to filter"
                : "Filter: " + selectedCategory + " (click again to show all)");

        for (int c = 0; c < CATEGORIES.length; c++) {
            final String cat = CATEGORIES[c];
            int total = 0;
            int taken = 0;
            for (int i = 0; i < dayMeds.length; i++) {
                if (cat.equals(resolveCategory(dayMeds[i]))) {
                    total++;
                    if (viewingToday && "TAKEN".equals(app.getController().getDoseStatus(patient, dayMeds[i]))) {
                        taken++;
                    }
                }
            }
            boolean isSelected = cat.equals(selectedCategory);
            categoryListPanel.add(buildCategoryRow(cat, taken, total, isSelected));
            if (c < CATEGORIES.length - 1) {
                categoryListPanel.add(Box.createVerticalStrut(10));
            }
        }
        categoryListPanel.revalidate();
        categoryListPanel.repaint();
    }

    private JPanel buildCategoryRow(final String category, int taken, int total, boolean selected) {
        JPanel row = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(selected ? new Color(0xE1, 0xF0, 0xEF) : GuiTheme.PRIMARY_LIGHT);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 14, 14));
                g2.setColor(selected ? GuiTheme.PRIMARY : GuiTheme.BORDER);
                g2.draw(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 14, 14));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        row.setOpaque(false);
        row.setLayout(new BoxLayout(row, BoxLayout.Y_AXIS));
        row.setBorder(BorderFactory.createEmptyBorder(10, 14, 12, 14));
        row.setCursor(new Cursor(Cursor.HAND_CURSOR));
        row.setAlignmentX(LEFT_ALIGNMENT);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(categoryPill(category), BorderLayout.WEST);
        JLabel countLbl = new JLabel(taken + "/" + total + " taken");
        countLbl.setFont(new Font(GuiTheme.SMALL_FONT.getName(), Font.BOLD, 12));
        countLbl.setForeground(GuiTheme.TEXT_DARK);
        top.add(countLbl, BorderLayout.EAST);

        row.add(top);
        row.add(Box.createVerticalStrut(8));
        row.add(GuiTheme.horizontalBar(taken, Math.max(1, total), categoryBarColor(category), false));

        row.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                selectedCategory = category.equals(selectedCategory) ? null : category;
                refreshStatus();
            }
        });
        return row;
    }

    private JPanel buildMedicationSubCard(final Medication m, boolean viewingToday) {
        JPanel sub = GuiTheme.softSubCard();
        sub.setLayout(new BorderLayout(14, 0));
        sub.setMaximumSize(new Dimension(CONTENT_MAX_W, 130));
        sub.setAlignmentX(LEFT_ALIGNMENT);

        // Left: crisp white rounded Time Tile
        JPanel timeTile = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(GuiTheme.CARD);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 14, 14));
                g2.setColor(GuiTheme.BORDER);
                g2.draw(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 14, 14));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        timeTile.setOpaque(false);
        timeTile.setPreferredSize(new Dimension(84, 68));
        timeTile.setLayout(new BoxLayout(timeTile, BoxLayout.Y_AXIS));
        timeTile.setBorder(BorderFactory.createEmptyBorder(12, 8, 10, 8));

        JLabel timeLbl = new JLabel(m.getTime(), JLabel.CENTER);
        timeLbl.setFont(new Font(GuiTheme.HEADER_FONT.getName(), Font.BOLD, 16));
        timeLbl.setForeground(GuiTheme.TEXT_DARK);
        timeLbl.setAlignmentX(CENTER_ALIGNMENT);

        JLabel periodLbl = new JLabel(periodOfDay(m.getTime()), JLabel.CENTER);
        periodLbl.setFont(GuiTheme.SMALL_FONT);
        periodLbl.setForeground(GuiTheme.TEXT_MUTED);
        periodLbl.setAlignmentX(CENTER_ALIGNMENT);

        timeTile.add(timeLbl);
        timeTile.add(Box.createVerticalStrut(2));
        timeTile.add(periodLbl);

        JPanel leftWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 2));
        leftWrap.setOpaque(false);
        leftWrap.add(timeTile);
        sub.add(leftWrap, BorderLayout.WEST);

        // Right/Centre: Medicine info + status pill + inline action pills
        JPanel details = new JPanel();
        details.setOpaque(false);
        details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));

        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        titleRow.setOpaque(false);
        titleRow.setAlignmentX(LEFT_ALIGNMENT);

        JLabel nameLbl = new JLabel(m.getName());
        nameLbl.setFont(new Font(GuiTheme.HEADER_FONT.getName(), Font.BOLD, 16));
        nameLbl.setForeground(GuiTheme.TEXT_DARK);
        titleRow.add(nameLbl);

        if (m.getDose() != null && !m.getDose().isEmpty()) {
            JLabel doseLbl = new JLabel(m.getDose());
            doseLbl.setFont(GuiTheme.BODY_FONT);
            doseLbl.setForeground(GuiTheme.TEXT_MUTED);
            titleRow.add(doseLbl);
        }

        titleRow.add(categoryPill(resolveCategory(m)));
        String status = viewingToday ? app.getController().getDoseStatus(patient, m) : "SCHEDULED";
        titleRow.add(statusPill(status));
        details.add(titleRow);
        details.add(Box.createVerticalStrut(4));

        String remarks = (m.getRemarks() != null && !m.getRemarks().isEmpty())
                ? m.getRemarks() + "  |  Stock: " + m.getStock() + " left"
                : "Schedule: " + m.getDays() + "  |  Stock: " + m.getStock() + " left";
        JLabel remarkLbl = new JLabel("  " + remarks);
        remarkLbl.setFont(GuiTheme.SMALL_FONT);
        remarkLbl.setForeground(GuiTheme.TEXT_MUTED);
        remarkLbl.setAlignmentX(LEFT_ALIGNMENT);
        details.add(remarkLbl);

        if (viewingToday) {
            details.add(Box.createVerticalStrut(10));
            JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            btnRow.setOpaque(false);
            btnRow.setAlignmentX(LEFT_ALIGNMENT);

            boolean isTaken = "TAKEN".equals(status);
            boolean isRecorded = isTaken || "SKIPPED".equals(status) || "MISSED".equals(status);

            JButton markTakenBtn = isTaken
                    ? GuiTheme.macaronButton("Taken", GuiTheme.ButtonTone.SAGE_GREEN)
                    : GuiTheme.macaronButton("Mark Taken", GuiTheme.ButtonTone.PRIMARY_GREEN);
            markTakenBtn.setPreferredSize(new Dimension(112, 34));
            markTakenBtn.setEnabled(!isRecorded);
            markTakenBtn.addActionListener(e -> confirmSingleDose(m));

            JButton skipBtn = GuiTheme.macaronButton("Skip", GuiTheme.ButtonTone.NEUTRAL);
            skipBtn.setPreferredSize(new Dimension(78, 34));
            skipBtn.setEnabled(!isRecorded);
            skipBtn.addActionListener(e -> skipSingleDose(m));

            JButton missBtn = GuiTheme.macaronButton("Miss", GuiTheme.ButtonTone.DUSTY_PINK);
            missBtn.setPreferredSize(new Dimension(78, 34));
            missBtn.setEnabled(!isRecorded);
            missBtn.addActionListener(e -> missSingleDose(m));

            btnRow.add(markTakenBtn);
            btnRow.add(skipBtn);
            btnRow.add(missBtn);
            details.add(btnRow);
        }

        sub.add(details, BorderLayout.CENTER);
        return sub;
    }

    private void rebuildStockBars() {
        stockListPanel.removeAll();
        int count = patient.getMedCount();
        if (count == 0) {
            stockListPanel.add(GuiTheme.hint("No medicines assigned yet."));
            return;
        }
        int maxScale = 20;
        for (int i = 0; i < count; i++) {
            int s = patient.getMedication(i).getStock();
            if (s > maxScale) {
                maxScale = s;
            }
        }
        for (int i = 0; i < count; i++) {
            Medication med = patient.getMedication(i);
            boolean low = med.isLowStock();

            JPanel item = new JPanel();
            item.setOpaque(false);
            item.setLayout(new BoxLayout(item, BoxLayout.Y_AXIS));
            item.setAlignmentX(LEFT_ALIGNMENT);

            JPanel labelRow = new JPanel(new BorderLayout());
            labelRow.setOpaque(false);
            JLabel medLbl = new JLabel(med.getName());
            medLbl.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.BOLD, 13));
            medLbl.setForeground(GuiTheme.TEXT_DARK);

            JLabel qtyLbl = new JLabel(med.getStock() + " left" + (low ? "  -  Low" : ""));
            qtyLbl.setFont(new Font(GuiTheme.SMALL_FONT.getName(), low ? Font.BOLD : Font.PLAIN, 12));
            qtyLbl.setForeground(low ? GuiTheme.WARNING : GuiTheme.TEXT_MUTED);

            labelRow.add(medLbl, BorderLayout.WEST);
            labelRow.add(qtyLbl, BorderLayout.EAST);

            item.add(labelRow);
            item.add(Box.createVerticalStrut(5));
            item.add(GuiTheme.stockBar(med.getStock(), maxScale, low));
            stockListPanel.add(item);

            if (i < count - 1) {
                stockListPanel.add(Box.createVerticalStrut(12));
            }
        }
        stockListPanel.revalidate();
        stockListPanel.repaint();
    }

    // ==================== HELPERS (ZERO COLLECTIONS) ====================

    private int countMedicationsOnDay(String dayCode) {
        int count = 0;
        for (int i = 0; i < patient.getMedCount(); i++) {
            if (patient.getMedication(i).runsOn(dayCode)) {
                count++;
            }
        }
        return count;
    }

    private Medication[] getMedicationsForDay(String dayCode) {
        int count = countMedicationsOnDay(dayCode);
        Medication[] out = new Medication[count];
        int idx = 0;
        for (int i = 0; i < patient.getMedCount(); i++) {
            Medication m = patient.getMedication(i);
            if (m.runsOn(dayCode)) {
                out[idx++] = m;
            }
        }
        // Sort chronologically by HH:mm using simple insertion sort (no Collections)
        for (int i = 1; i < out.length; i++) {
            Medication key = out[i];
            int j = i - 1;
            while (j >= 0 && out[j].getTime().compareTo(key.getTime()) > 0) {
                out[j + 1] = out[j];
                j--;
            }
            out[j + 1] = key;
        }
        return out;
    }

    private Medication[] filterMedicationsByCategory(Medication[] source, String category) {
        if (category == null || category.isEmpty()) {
            return source;
        }
        int count = 0;
        for (int i = 0; i < source.length; i++) {
            if (category.equals(resolveCategory(source[i]))) {
                count++;
            }
        }
        Medication[] out = new Medication[count];
        int idx = 0;
        for (int i = 0; i < source.length; i++) {
            if (category.equals(resolveCategory(source[i]))) {
                out[idx++] = source[i];
            }
        }
        return out;
    }

    /** Classifies a medication into one of the four calm wellness categories using name/remarks. */
    private static String resolveCategory(Medication m) {
        String text = ((m.getName() == null ? "" : m.getName()) + " "
                + (m.getRemarks() == null ? "" : m.getRemarks())).toLowerCase();
        if (text.contains("vitamin") || text.contains("omega") || text.contains("calcium")
                || text.contains("zinc") || text.contains("iron") || text.contains("supplement")
                || text.contains("fish oil") || text.contains("magnesium")) {
            return "Supplements";
        }
        if (text.contains("statin") || text.contains("cholesterol") || text.contains("lipid")) {
            return "Cholesterol";
        }
        if (text.contains("amlodipine") || text.contains("losartan") || text.contains("lisinopril")
                || text.contains("atenolol") || text.contains("aspirin") || text.contains("heart")
                || text.contains("blood pressure") || text.contains("bp")) {
            return "Heart & BP";
        }
        return "Chronic Care";
    }

    private static JLabel categoryPill(String category) {
        if ("Heart & BP".equals(category)) {
            return GuiTheme.pillBadge(category, GuiTheme.ERROR_LIGHT, GuiTheme.ERROR);
        }
        if ("Cholesterol".equals(category)) {
            return GuiTheme.pillBadge(category, GuiTheme.ButtonTone.LIGHT_LAVENDER.fill,
                    GuiTheme.ButtonTone.LIGHT_LAVENDER.text);
        }
        if ("Supplements".equals(category)) {
            return GuiTheme.pillBadge(category, GuiTheme.SUCCESS_LIGHT, GuiTheme.SUCCESS);
        }
        return GuiTheme.pillBadge(category, new Color(0xE1, 0xF0, 0xEF), GuiTheme.PRIMARY);
    }

    private static Color categoryBarColor(String category) {
        if ("Heart & BP".equals(category)) return GuiTheme.ERROR;
        if ("Cholesterol".equals(category)) return new Color(0x6B, 0x5B, 0xA8);
        if ("Supplements".equals(category)) return GuiTheme.SUCCESS;
        return GuiTheme.PRIMARY;
    }

    private static JLabel statusPill(String status) {
        switch (status == null ? "" : status) {
            case "TAKEN":
                return GuiTheme.pillBadge("Taken", GuiTheme.SUCCESS_LIGHT, GuiTheme.SUCCESS);
            case "SKIPPED":
                return GuiTheme.pillBadge("Skipped", GuiTheme.WARNING_LIGHT, GuiTheme.WARNING);
            case "MISSED":
                return GuiTheme.pillBadge("Missed", GuiTheme.ERROR_LIGHT, GuiTheme.ERROR);
            case "DUE":
                return GuiTheme.pillBadge("Due", GuiTheme.WARNING_LIGHT, GuiTheme.WARNING);
            default:
                return GuiTheme.pillBadge("Scheduled", new Color(0xE1, 0xF0, 0xEF), GuiTheme.PRIMARY);
        }
    }

    private static String periodOfDay(String time) {
        if (time == null || time.length() < 2) {
            return "Day";
        }
        try {
            int hr = Integer.parseInt(time.substring(0, 2));
            if (hr < 12) return "Morning";
            if (hr < 17) return "Afternoon";
            return "Evening";
        } catch (NumberFormatException e) {
            return "Day";
        }
    }

    private static String timeGreeting(String time) {
        String p = periodOfDay(time);
        if ("Morning".equals(p)) return "Good morning";
        if ("Afternoon".equals(p)) return "Good afternoon";
        return "Good evening";
    }

    // ==================== FEATURE ACTIONS (ALL CONTROLLER-BACKED) ====================

    private void confirmSingleDose(Medication m) {
        try {
            String result = app.getController().confirmDose(patient, m.getId());
            GuiDialog.showSuccess(this, "Dose Confirmed", result);
            app.refreshClock();
            refreshStatus();
        } catch (PillBoxException e) {
            errorDialog("Confirm Dose", e.getMessage());
        }
    }

    private void skipSingleDose(Medication m) {
        boolean confirm = GuiDialog.showConfirm(this, "Confirm Skip",
                "Skip " + m.getName() + " (" + m.getTime() + ")?\nNo pill will be removed from stock.",
                "Yes, Skip", "Cancel", false);
        if (!confirm) {
            return;
        }
        try {
            String result = app.getController().skipDose(patient, m.getId());
            infoDialog("Dose Skipped", result);
            refreshStatus();
        } catch (PillBoxException e) {
            errorDialog("Skip Dose", e.getMessage());
        }
    }

    private void missSingleDose(Medication m) {
        boolean confirm = GuiDialog.showConfirm(this, "Record Missed Dose",
                "Mark " + m.getName() + " (" + m.getTime() + ") as MISSED?\n"
                        + "Your linked caregiver will receive a simulated missed-dose alert.",
                "Mark Missed", "Cancel", true);
        if (!confirm) {
            return;
        }
        try {
            String result = app.getController().markDoseMissed(patient, m.getId());
            GuiDialog.showWarning(this, "Missed Dose Recorded", result);
            refreshStatus();
        } catch (PillBoxException e) {
            errorDialog("Record Missed Dose", e.getMessage());
        }
    }

    private void openHealthHistory() {
        if (patient != null) {
            app.openHealthHistoryFor(patient);
        }
    }

    private void openTCMAssistant() {
        if (patient != null) {
            app.openTCMAssistantFor(patient);
        }
    }

    private void showHistory() {
        if (patient != null) {
            app.openDoseHistoryFor(patient);
        }
    }

    private void confirmDose() {
        Medication[] due = app.getController().getDueMedications(patient);
        if (due == null || due.length == 0) {
            infoDialog("Confirm dose",
                    "No medicine is due right now.\n(Doses are due for 30 minutes from their scheduled time.)");
            return;
        }
        JCheckBox[] boxes = new JCheckBox[due.length];
        String[] medIds = new String[due.length];
        buildDueList(due, boxes, medIds);

        JPanel form = new JPanel(new BorderLayout(0, 8));
        form.setBackground(GuiTheme.CARD);
        form.add(GuiTheme.label("Select the medicine(s) you have taken:"), BorderLayout.NORTH);
        form.add(dueListScrollPane(boxes), BorderLayout.CENTER);

        if (!GuiDialog.showForm(this, "Confirm Dose Taken",
                "Select the due medicine(s) you have taken",
                form, "Confirm Taken", "Cancel", GuiTheme.ButtonTone.SAGE_GREEN)) {
            return;
        }

        int selectedCount = 0;
        for (int i = 0; i < boxes.length; i++) {
            if (boxes[i].isSelected()) selectedCount++;
        }
        if (selectedCount == 0) {
            GuiDialog.showWarning(this, "No Medicine Selected",
                    "Please tick at least one medicine before confirming.");
            return;
        }

        StringBuilder success = new StringBuilder();
        StringBuilder errors = new StringBuilder();
        int confirmed = 0;
        for (int i = 0; i < boxes.length; i++) {
            if (!boxes[i].isSelected()) continue;
            try {
                String result = app.getController().confirmDose(patient, medIds[i]);
                confirmed++;
                success.append(result).append("\n");
            } catch (PillBoxException e) {
                errors.append(medIds[i]).append(": ").append(e.getMessage()).append("\n");
            }
        }
        if (confirmed == 0 && errors.length() > 0) {
            errorDialog("Confirm dose", errors.toString().trim());
        } else if (confirmed > 0) {
            String message = success.toString().trim();
            if (errors.length() > 0) {
                message += "\n\nCould not confirm:\n" + errors.toString().trim();
            }
            infoDialog("Dose confirmed", message);
            app.refreshClock();
            refreshStatus();
        }
    }

    private void skipDose() {
        Medication[] due = app.getController().getDueMedications(patient);
        if (due == null || due.length == 0) {
            infoDialog("Skip dose",
                    "No medicine is due right now.\n(Doses are due for 30 minutes from their scheduled time.)");
            return;
        }
        JCheckBox[] boxes = new JCheckBox[due.length];
        String[] medIds = new String[due.length];
        buildDueList(due, boxes, medIds);

        JPanel form = new JPanel(new BorderLayout(0, 8));
        form.setBackground(GuiTheme.CARD);
        form.add(GuiTheme.label("Select the medicine(s) you deliberately skip:"), BorderLayout.NORTH);
        form.add(dueListScrollPane(boxes), BorderLayout.CENTER);

        if (!GuiDialog.showForm(this, "Skip Dose",
                "Select the due medicine(s) you deliberately skip",
                form, "Continue", "Cancel", GuiTheme.ButtonTone.SOFT_PEACH)) {
            return;
        }

        int selectedCount = 0;
        for (int i = 0; i < boxes.length; i++) {
            if (boxes[i].isSelected()) selectedCount++;
        }
        if (selectedCount == 0) {
            GuiDialog.showWarning(this, "No Medicine Selected",
                    "Please tick at least one medicine before skipping.");
            return;
        }

        if (!GuiDialog.showConfirm(this, "Confirm Skip",
                "Skip the selected dose(s)?\nNo pill will be removed from stock.",
                "Yes, Skip", "Cancel", false)) {
            return;
        }

        StringBuilder success = new StringBuilder();
        StringBuilder errors = new StringBuilder();
        int skipped = 0;
        for (int i = 0; i < boxes.length; i++) {
            if (!boxes[i].isSelected()) continue;
            try {
                String result = app.getController().skipDose(patient, medIds[i]);
                skipped++;
                success.append(result).append("\n");
            } catch (PillBoxException e) {
                errors.append(boxes[i].getText()).append(": ").append(e.getMessage()).append("\n");
            }
        }
        if (skipped == 0 && errors.length() > 0) {
            errorDialog("Skip dose", errors.toString().trim());
        } else if (skipped > 0) {
            String message = success.toString().trim();
            if (errors.length() > 0) {
                message += "\n\nCould not skip:\n" + errors.toString().trim();
            }
            infoDialog("Dose skipped", message);
            refreshStatus();
        }
    }

    private void buildDueList(Medication[] due, JCheckBox[] boxes, String[] medIds) {
        for (int i = 0; i < due.length; i++) {
            Medication m = due[i];
            medIds[i] = m.getId();
            String label = m.getName() + "  -  " + m.getTime()
                    + (m.getDose() == null || m.getDose().isEmpty() ? "" : "  -  " + m.getDose());
            boxes[i] = new JCheckBox(label);
            boxes[i].setFont(GuiTheme.BODY_FONT);
            boxes[i].setBackground(GuiTheme.CARD);
            boxes[i].setForeground(GuiTheme.TEXT_DARK);
            boxes[i].setFocusPainted(false);
        }
    }

    private JScrollPane dueListScrollPane(JCheckBox[] boxes) {
        JPanel list = new JPanel();
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setBackground(GuiTheme.CARD);
        for (int i = 0; i < boxes.length; i++) {
            list.add(boxes[i]);
        }
        JScrollPane listScroll = new JScrollPane(list);
        listScroll.setPreferredSize(new Dimension(340, Math.min(150, boxes.length * 34 + 12)));
        listScroll.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        return listScroll;
    }

    private void emergency() {
        try {
            String result = app.getController().pressEmergency(patient);
            GuiDialog.showWarning(this, "Emergency Alert Sent", result);
        } catch (PillBoxException e) {
            errorDialog("Emergency Failed", e.getMessage());
        }
    }

    private void askHabitTipsInline() {
        if (patient == null) {
            return;
        }
        final Patient p = patient;
        newTipBtn.setEnabled(false);
        habitTipArea.setText("Asking the AI Habit Companion... Please wait.");
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                return app.getController().getHabitTipsText(p);
            }

            @Override
            protected void done() {
                newTipBtn.setEnabled(true);
                try {
                    String tip = get();
                    habitTipArea.setText(tip == null || tip.trim().isEmpty()
                            ? "Keep your pill box near something you use every day."
                            : tip.trim());
                } catch (Exception ex) {
                    habitTipArea.setText("AI Habit Companion is temporarily unavailable. "
                            + "Tip: Keep your pill box next to a daily routine item like your morning glass of water.");
                }
            }
        }.execute();
    }

    private void changeAlarmMode() {
        JPanel radios = new JPanel(new FlowLayout(FlowLayout.CENTER, 16, 8));
        radios.setOpaque(false);
        JRadioButton loud = new JRadioButton("LOUD");
        JRadioButton vibrate = new JRadioButton("VIBRATE");
        JRadioButton both = new JRadioButton("BOTH");
        JRadioButton[] allRadios = {loud, vibrate, both};
        for (int i = 0; i < allRadios.length; i++) {
            allRadios[i].setFont(GuiTheme.BODY_FONT);
            allRadios[i].setForeground(GuiTheme.TEXT_DARK);
            allRadios[i].setOpaque(false);
        }
        String current = patient.getAlarmMode();
        if ("VIBRATE".equals(current)) vibrate.setSelected(true);
        else if ("BOTH".equals(current)) both.setSelected(true);
        else loud.setSelected(true);

        ButtonGroup group = new ButtonGroup();
        group.add(loud);
        group.add(vibrate);
        group.add(both);
        radios.add(loud);
        radios.add(vibrate);
        radios.add(both);

        if (GuiDialog.showForm(this, "Change Alarm Mode",
                "How should the smart pill box alert you?",
                radios, "Save Mode", "Cancel", GuiTheme.ButtonTone.LIGHT_LAVENDER)) {
            String chosen = loud.isSelected() ? "LOUD" : vibrate.isSelected() ? "VIBRATE" : "BOTH";
            patient.setAlarmMode(chosen);
            app.getController().saveAll();
            refreshStatus();
            GuiDialog.showSuccess(this, "Alarm Mode Updated", "Alarm mode set to " + chosen + ".");
        }
    }

    private void infoDialog(String title, String message) {
        GuiDialog.showInfo(this, title, message);
    }

    private void errorDialog(String title, String message) {
        GuiDialog.showError(this, title, message);
    }
}
