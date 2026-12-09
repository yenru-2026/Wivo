import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/**
 * Main application window for Wivo (Smart Pill Box Simulator).
 *
 * Owns ONE PillBoxController and switches screens cleanly inside a single
 * CardLayout without spawning duplicate windows. Provides:
 *  - Visible-card-aware preferred sizing so shorter screens (e.g. Dose History,
 *    Result, Login, Register) never stretch vertically or hide their Back button.
 *  - Plain-array navigation history stack (zero Java Collections) with role-aware
 *    goBack() so every secondary screen returns to its true caller.
 *  - Automatic scroll-to-top on every screen transition.
 */
public class GuiMain {

    public static final String WELCOME = "WELCOME";
    public static final String LOGIN = "LOGIN";
    public static final String REGISTER = "REGISTER";
    public static final String RESULT = "RESULT";
    public static final String PATIENT = "PATIENT";
    public static final String CAREGIVER = "CAREGIVER";
    public static final String REPORTS = "REPORTS";
    public static final String SIMTIME = "SIMTIME";
    public static final String STOCK = "STOCK";
    public static final String ALERTS = "ALERTS";
    public static final String LOGS = "LOGS";
    public static final String HEALTH = "HEALTH";
    public static final String HEALTH_HISTORY = "HEALTH_HISTORY";
    public static final String TCM_ASSISTANT = "TCM_ASSISTANT";
    public static final String TCM_HISTORY = "TCM_HISTORY";

    private final PillBoxController controller = new PillBoxController();

    /** Screens registered in CardLayout. */
    private final GuiWelcomePanel welcomePanel = new GuiWelcomePanel(this);
    private final GuiLoginPanel loginPanel = new GuiLoginPanel(this);
    private final GuiRegisterPanel registerPanel = new GuiRegisterPanel(this);
    private final GuiPatientPanel patientPanel = new GuiPatientPanel(this);
    private final GuiCaregiverPanel caregiverPanel = new GuiCaregiverPanel(this);
    private final GuiReportsPanel reportsPanel = new GuiReportsPanel(this);
    private final GuiResultPanel resultPanel = new GuiResultPanel(this);
    private final GuiSimTimePanel simTimePanel = new GuiSimTimePanel(this);
    private final GuiStockPanel stockPanel = new GuiStockPanel(this);
    private final GuiAlertsPanel alertsPanel = new GuiAlertsPanel(this);
    private final GuiLogsPanel logsPanel = new GuiLogsPanel(this);
    private final GuiHealthImagePanel healthImagePanel = new GuiHealthImagePanel(this);
    private final GuiHealthHistoryPanel healthHistoryPanel = new GuiHealthHistoryPanel(this);
    private final GuiTCMAssistantPanel tcmAssistantPanel = new GuiTCMAssistantPanel(this);
    private final GuiTCMHistoryPanel tcmHistoryPanel = new GuiTCMHistoryPanel(this);

    private final CardLayout cards = new CardLayout();

    /**
     * Card holder that reports ONLY the currently visible card's preferred size.
     * Prevents tall cards (like Patient Dashboard) from forcing shorter screens
     * (like Dose History / Result / Stock / Alerts) to stretch and push their
     * Back buttons below the visible viewport.
     */
    private final JPanel screenHolder = new JPanel(cards) {
        @Override
        public Dimension getPreferredSize() {
            Component[] children = getComponents();
            for (int i = 0; i < children.length; i++) {
                if (children[i].isVisible()) {
                    Dimension d = children[i].getPreferredSize();
                    java.awt.Insets ins = getInsets();
                    return new Dimension(d.width + ins.left + ins.right,
                            d.height + ins.top + ins.bottom);
                }
            }
            return super.getPreferredSize();
        }
    };

    private JScrollPane mainScroll;
    private final JFrame frame = new JFrame("Wivo - Smart Pill Box");

    /** Active session + selected caregiver patient + plain-array navigation stack. */
    private User activeUser;
    private String selectedCaregiverPatientId;
    private String currentScreen = WELCOME;
    private final String[] navStack = new String[64];
    private int navDepth = 0;

    /** Header session badge & bottom simulated clock strip. */
    private final JLabel sessionPill = GuiTheme.pillBadge(
            "Guest", GuiTheme.PRIMARY_LIGHT, GuiTheme.TEXT_MUTED);
    private final JLabel clockLabel = new JLabel(" ", SwingConstants.CENTER);

    public GuiMain() {
        controller.initialize();
        buildFrame();
    }

    private void buildFrame() {
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.setPreferredSize(new Dimension(760, 740));
        frame.setMinimumSize(new Dimension(560, 560));
        frame.getContentPane().setBackground(GuiTheme.BACKGROUND);

        // ---- top banner (CalmBox Clinical Calm light header) ----
        JPanel banner = new JPanel(new BorderLayout());
        banner.setBackground(GuiTheme.CARD);
        banner.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, GuiTheme.BORDER),
                BorderFactory.createEmptyBorder(12, 20, 12, 20)));

        JPanel brandLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brandLeft.setOpaque(false);
        brandLeft.add(new JLabel(GuiTheme.brandIcon()));
        JLabel appTitle = new JLabel("Wivo");
        appTitle.setFont(GuiTheme.TITLE_FONT);
        appTitle.setForeground(GuiTheme.TEXT_DARK);
        brandLeft.add(appTitle);
        brandLeft.add(GuiTheme.pillBadge("Smart Pill Box",
                new Color(0xE1, 0xF0, 0xEF), GuiTheme.PRIMARY));
        banner.add(brandLeft, BorderLayout.WEST);

        JPanel brandRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        brandRight.setOpaque(false);
        sessionPill.setVisible(false);
        brandRight.add(sessionPill);
        banner.add(brandRight, BorderLayout.EAST);

        // ---- bottom clock strip ----
        JPanel statusBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 7));
        statusBar.setBackground(GuiTheme.CARD);
        statusBar.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GuiTheme.BORDER));
        clockLabel.setFont(GuiTheme.BODY_FONT);
        clockLabel.setForeground(GuiTheme.PRIMARY);
        JLabel clockCaption = new JLabel("Simulated time:");
        clockCaption.setFont(GuiTheme.SMALL_FONT);
        clockCaption.setForeground(GuiTheme.TEXT_MUTED);
        statusBar.add(clockCaption);
        statusBar.add(clockLabel);

        // ---- screens as cards ----
        screenHolder.setBackground(GuiTheme.BACKGROUND);
        screenHolder.setBorder(BorderFactory.createEmptyBorder(14, 16, 12, 16));
        screenHolder.add(welcomePanel, WELCOME);
        screenHolder.add(loginPanel, LOGIN);
        screenHolder.add(registerPanel, REGISTER);
        screenHolder.add(patientPanel, PATIENT);
        screenHolder.add(caregiverPanel, CAREGIVER);
        screenHolder.add(reportsPanel, REPORTS);
        screenHolder.add(resultPanel, RESULT);
        screenHolder.add(simTimePanel, SIMTIME);
        screenHolder.add(stockPanel, STOCK);
        screenHolder.add(alertsPanel, ALERTS);
        screenHolder.add(logsPanel, LOGS);
        screenHolder.add(healthImagePanel, HEALTH);
        screenHolder.add(healthHistoryPanel, HEALTH_HISTORY);
        screenHolder.add(tcmAssistantPanel, TCM_ASSISTANT);
        screenHolder.add(tcmHistoryPanel, TCM_HISTORY);

        mainScroll = new JScrollPane(screenHolder);
        mainScroll.setBorder(null);
        mainScroll.setBackground(GuiTheme.BACKGROUND);
        mainScroll.getViewport().setBackground(GuiTheme.BACKGROUND);
        mainScroll.getVerticalScrollBar().setUnitIncrement(16);
        mainScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        mainScroll.getHorizontalScrollBar().setUnitIncrement(16);

        frame.add(banner, BorderLayout.NORTH);
        frame.add(mainScroll, BorderLayout.CENTER);
        frame.add(statusBar, BorderLayout.SOUTH);

        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                controller.saveAll();
                System.exit(0);
            }
        });

        frame.pack();
        frame.setLocationRelativeTo(null);
        refreshClock();
    }

    // ---------- navigation API (plain-array history stack, role-aware) ----------

    /** Navigates to the named card, pushing the current screen onto the history stack. */
    public void showScreen(String name) {
        navigateTo(name, true);
    }

    /** Internal navigator controlling whether the previous screen is recorded on the stack. */
    private void navigateTo(String name, boolean pushHistory) {
        if (name == null) {
            return;
        }
        // Reset stack when landing on a root screen (Welcome / Patient / Caregiver)
        if (WELCOME.equals(name) || PATIENT.equals(name) || CAREGIVER.equals(name)) {
            clearHistory();
        } else if (pushHistory && currentScreen != null && !currentScreen.equals(name)) {
            pushHistory(currentScreen);
        }

        currentScreen = name;
        cards.show(screenHolder, name);
        refreshClock();

        // Refresh stateful panels on entry so no stale data is shown
        if (PATIENT.equals(name)) {
            patientPanel.refreshStatus();
        } else if (CAREGIVER.equals(name)) {
            caregiverPanel.refreshSummary();
        } else if (SIMTIME.equals(name)) {
            simTimePanel.refresh();
        } else if (REGISTER.equals(name)) {
            registerPanel.refresh();
        } else if (LOGIN.equals(name)) {
            loginPanel.resetToRoleSelection();
        }

        screenHolder.revalidate();
        screenHolder.repaint();
        scrollToTop();
    }

    /**
     * Returns to the previous screen in the navigation history stack.
     * Falls back cleanly to the logged-in user's role dashboard (or WELCOME)
     * if the stack is empty or a screen is no longer valid for the active role.
     */
    public void goBack() {
        String target = popHistory();
        if (target == null || !isAllowedForCurrentRole(target)) {
            target = defaultHomeScreen();
        }
        navigateTo(target, false);
    }

    /**
     * Returns to the previous screen in the history stack, or falls back to
     * fallbackTarget if the history stack is empty.
     */
    public void goBackOr(String fallbackTarget) {
        String target = popHistory();
        if (target == null || !isAllowedForCurrentRole(target)) {
            if (fallbackTarget != null && isAllowedForCurrentRole(fallbackTarget)) {
                target = fallbackTarget;
            } else {
                target = defaultHomeScreen();
            }
        }
        navigateTo(target, false);
    }

    /** Clears active session and navigation stack, returning cleanly to Welcome. */
    public void logout() {
        activeUser = null;
        selectedCaregiverPatientId = null;
        clearHistory();
        updateSessionPill();
        navigateTo(WELCOME, false);
    }

    public String getSelectedCaregiverPatientId() {
        return selectedCaregiverPatientId;
    }

    public void setSelectedCaregiverPatientId(String patientId) {
        this.selectedCaregiverPatientId = (patientId == null || patientId.trim().isEmpty())
                ? null : patientId.trim();
    }

    /** Resets the main scroll pane to the top-left corner (used on screen/subview switches). */
    public void scrollToTop() {
        if (mainScroll != null) {
            SwingUtilities.invokeLater(() -> {
                mainScroll.getVerticalScrollBar().setValue(0);
                mainScroll.getHorizontalScrollBar().setValue(0);
                screenHolder.revalidate();
            });
        }
    }

    private void pushHistory(String screen) {
        if (navDepth > 0 && navStack[navDepth - 1].equals(screen)) {
            return;
        }
        if (navDepth >= navStack.length) {
            // Shift left by 1 to retain most recent navigation history
            for (int i = 1; i < navStack.length; i++) {
                navStack[i - 1] = navStack[i];
            }
            navDepth = navStack.length - 1;
        }
        navStack[navDepth] = screen;
        navDepth++;
    }

    private String popHistory() {
        if (navDepth <= 0) {
            return null;
        }
        navDepth--;
        String top = navStack[navDepth];
        navStack[navDepth] = null;
        return top;
    }

    private void clearHistory() {
        for (int i = 0; i < navDepth; i++) {
            navStack[i] = null;
        }
        navDepth = 0;
    }

    private String defaultHomeScreen() {
        if (activeUser instanceof Patient) return PATIENT;
        if (activeUser instanceof Caregiver) return CAREGIVER;
        return WELCOME;
    }

    private boolean isAllowedForCurrentRole(String screen) {
        if (activeUser instanceof Patient) {
            return !CAREGIVER.equals(screen) && !STOCK.equals(screen)
                    && !ALERTS.equals(screen) && !REPORTS.equals(screen)
                    && !HEALTH.equals(screen);
        }
        if (activeUser instanceof Caregiver) {
            return !PATIENT.equals(screen) && !TCM_ASSISTANT.equals(screen);
        }
        return WELCOME.equals(screen) || LOGIN.equals(screen)
                || REGISTER.equals(screen) || SIMTIME.equals(screen)
                || RESULT.equals(screen);
    }

    private void updateSessionPill() {
        if (activeUser == null) {
            sessionPill.setVisible(false);
        } else if (activeUser instanceof Patient) {
            sessionPill.setText("Patient: " + activeUser.getName() + " (" + activeUser.getId() + ")");
            sessionPill.setBackground(new Color(0xE1, 0xF0, 0xEF));
            sessionPill.setForeground(GuiTheme.PRIMARY);
            sessionPill.setVisible(true);
        } else {
            sessionPill.setText("Caregiver: " + activeUser.getName() + " (" + activeUser.getId() + ")");
            sessionPill.setBackground(GuiTheme.PRIMARY_LIGHT);
            sessionPill.setForeground(GuiTheme.TEXT_DARK);
            sessionPill.setVisible(true);
        }
    }

    public User getActiveUser() {
        return activeUser;
    }

    public String getCurrentScreen() {
        return currentScreen;
    }

    /** Shows the shared result page filled with controller-produced text. */
    public void showResult(String title, String text, String backTarget) {
        resultPanel.display(title, text, backTarget);
        showScreen(RESULT);
    }

    /** The single shared controller instance. */
    public PillBoxController getController() {
        return controller;
    }

    /** Re-reads the simulated day and time from the controller and repaints the strip. */
    public void refreshClock() {
        clockLabel.setText(controller.getCurrentDay() + "  " + controller.getCurrentTime()
                + "  (" + controller.getSimulatedDate() + ")");
    }

    // ---------- role-aware screen openers ----------

    public void openReportsFor(Caregiver c) {
        reportsPanel.openFor(c, selectedCaregiverPatientId);
        showScreen(REPORTS);
    }

    public void openStockFor(Caregiver c) {
        stockPanel.openFor(c, selectedCaregiverPatientId);
        showScreen(STOCK);
    }

    public void refreshStockTable() {
        stockPanel.refreshTable();
    }

    public void openAlertsFor(Caregiver c) {
        alertsPanel.openFor(c, selectedCaregiverPatientId);
        showScreen(ALERTS);
    }

    /** Opens the Dose Log table screen for a caregiver (filtered to selected patient when set). */
    public void openLogsFor(Caregiver c) {
        logsPanel.openFor(c, selectedCaregiverPatientId);
        showScreen(LOGS);
    }

    /** Opens the Dose History table screen for the logged-in patient. */
    public void openDoseHistoryFor(Patient p) {
        logsPanel.openFor(p);
        showScreen(LOGS);
    }

    /** Opens the correct dashboard for a logged-in user and initializes session state. */
    public void openDashboardFor(User user) {
        this.activeUser = user;
        this.selectedCaregiverPatientId = null;
        clearHistory();
        updateSessionPill();
        if (user instanceof Patient) {
            patientPanel.openFor((Patient) user);
            navigateTo(PATIENT, false);
        } else if (user instanceof Caregiver) {
            caregiverPanel.openFor((Caregiver) user);
            navigateTo(CAREGIVER, false);
        }
    }

    public void openHealthImagesFor(Caregiver c) {
        healthImagePanel.openFor(c, selectedCaregiverPatientId);
        showScreen(HEALTH);
    }

    public void openHealthHistoryFor(Patient p) {
        healthHistoryPanel.openFor(p);
        showScreen(HEALTH_HISTORY);
    }

    public void openHealthHistoryFor(Caregiver c) {
        healthHistoryPanel.openFor(c, selectedCaregiverPatientId);
        showScreen(HEALTH_HISTORY);
    }

    public void openTCMAssistantFor(Patient p) {
        tcmAssistantPanel.openFor(p);
        showScreen(TCM_ASSISTANT);
    }

    public void openTCMHistoryFor(Patient p) {
        tcmHistoryPanel.openFor(p);
        showScreen(TCM_HISTORY);
    }

    public void openTCMHistoryFor(Caregiver c) {
        tcmHistoryPanel.openFor(c, selectedCaregiverPatientId);
        showScreen(TCM_HISTORY);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            GuiTheme.install();
            new GuiMain().frame.setVisible(true);
        });
    }
}
