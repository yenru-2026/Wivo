import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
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
 * Main application window for the Smart Pill Box GUI (GUI phase, Member 1).
 *
 * Owns ONE PillBoxController (the same backend the console uses - untouched)
 * and switches screens with a CardLayout. Pure navigation and presentation:
 * every action goes through existing controller methods.
 * The simulated-time functions live in the caregiver dashboard (and the
 * shared clock strip); the standalone clock screen was retired.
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

    /** The role screens + shared result/sim-time/stock/alerts/logs pages. */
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

    private final PillBoxController controller = new PillBoxController();
    private final CardLayout cards = new CardLayout();
    private final JPanel screenHolder = new JPanel(cards);
    private final JFrame frame = new JFrame("Smart Pill Box Simulator");

    /** Status strip at the bottom: shows the simulated day/time everywhere.
     *  Filled by refreshClock() during startup - never a hardcoded default. */
    private final JLabel clockLabel = new JLabel(" ", SwingConstants.CENTER);

    public GuiMain() {
        controller.initialize();          // loads data files / demo accounts / saved time
        buildFrame();
    }

    private void buildFrame() {
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.setPreferredSize(new Dimension(620, 660));
        frame.setMinimumSize(new Dimension(480, 520));
        frame.getContentPane().setBackground(GuiTheme.BACKGROUND);

        // ---- top banner ----
        JPanel banner = new JPanel(new BorderLayout());
        banner.setBackground(GuiTheme.PRIMARY);
        banner.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        JLabel appTitle = new JLabel("Smart Pill Box Simulator");
        appTitle.setFont(GuiTheme.HEADER_FONT);
        appTitle.setForeground(Color.WHITE);
        banner.add(appTitle, BorderLayout.WEST);

        // ---- bottom clock strip ----
        JPanel statusBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 6));
        statusBar.setBackground(GuiTheme.PRIMARY_LIGHT);
        clockLabel.setFont(GuiTheme.BODY_FONT);
        clockLabel.setForeground(GuiTheme.PRIMARY_DARK);
        statusBar.add(new JLabel("Simulated time:") {{ setFont(GuiTheme.SMALL_FONT); setForeground(GuiTheme.TEXT_MUTED); }});
        statusBar.add(clockLabel);

        // ---- screens as cards ----
        screenHolder.setBackground(GuiTheme.BACKGROUND);
        screenHolder.setBorder(BorderFactory.createEmptyBorder(14, 14, 8, 14));
        screenHolder.add(new GuiWelcomePanel(this), WELCOME);
        screenHolder.add(new GuiLoginPanel(this), LOGIN);
        screenHolder.add(new GuiRegisterPanel(this), REGISTER);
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

        // Wrap the cards in a scroll pane: at small window sizes the screens
        // scroll vertically (and horizontally only when truly necessary)
        // instead of clipping, and the clock strip stays visible.
        JScrollPane scroll = new JScrollPane(screenHolder);
        scroll.setBorder(null);
        scroll.setBackground(GuiTheme.BACKGROUND);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scroll.getHorizontalScrollBar().setUnitIncrement(16);

        frame.add(banner, BorderLayout.NORTH);
        frame.add(scroll, BorderLayout.CENTER);
        frame.add(statusBar, BorderLayout.SOUTH);

        // Save data on window close - same guarantee the console exit gives.
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                controller.saveAll();
                System.exit(0);
            }
        });

        frame.pack();
        frame.setLocationRelativeTo(null);   // centre on screen

        // Sync the clock strip with the controller state loaded by initialize()
        // (data/settings.txt), instead of leaving the construction-time default
        // "MON 08:00" on screen until the first navigation happens.
        refreshClock();
    }

    // ---------- navigation API used by all screens ----------

    /** Shows the card registered under the given name. */
    public void showScreen(String name) {
        cards.show(screenHolder, name);
        refreshClock();
        // The patient dashboard's Medication Status depends on the simulated
        // clock; refresh it whenever the dashboard is shown (covers time
        // changes, missed-dose simulations and account switches).
        if (PATIENT.equals(name)) {
            patientPanel.refreshStatus();
        }
        // The Simulated Time Setting screen shows the live clock; refresh it
        // whenever it is opened.
        if (SIMTIME.equals(name)) {
            simTimePanel.refresh();
        }
    }

    /** Members 2-4 call this to plug their panels into the same window. */
    public void addScreen(JPanel panel, String name) {
        screenHolder.add(panel, name);
    }

    /** Shows the shared result page filled with a controller-produced text. */
    public void showResult(String title, String text, String backTarget) {
        resultPanel.display(title, text, backTarget);
        showScreen(RESULT);
    }

    /** The single shared controller instance (read-only access for screens). */
    public PillBoxController getController() {
        return controller;
    }

    /** Re-reads the simulated day and time from the controller and repaints the strip. */
    public void refreshClock() {
        clockLabel.setText(controller.getCurrentDay() + "  " + controller.getCurrentTime()
                + "  (" + controller.getSimulatedDate() + ")");
    }

    /**
     * Opens the reports screen for a caregiver (M4). Called by the caregiver
     * dashboard; keeps the reports panel's context and Back button correct.
     */
    public void openReportsFor(Caregiver c) {
        reportsPanel.openFor(c);
        showScreen(REPORTS);
    }

    /**
     * Opens the medicine stock table screen for a caregiver. Called by the
     * caregiver dashboard; the panel refreshes its rows from the backend.
     */
    public void openStockFor(Caregiver c) {
        stockPanel.openFor(c);
        showScreen(STOCK);
    }

    /** Rebuilds the stock table rows from the backend (after add-medicine etc.). */
    public void refreshStockTable() {
        stockPanel.refreshTable();
    }

    /** Opens the alerts table screen for a caregiver. */
    public void openAlertsFor(Caregiver c) {
        alertsPanel.openFor(c);
        showScreen(ALERTS);
    }

    /** Opens the dose log table screen for a caregiver. */
    public void openLogsFor(Caregiver c) {
        logsPanel.openFor(c);
        showScreen(LOGS);
    }

    /**
     * Opens the correct dashboard for a logged-in user (polymorphic dispatch:
     * Patient -> patient dashboard, Caregiver -> caregiver dashboard).
     * Called by the login screen after a successful controller.login().
     */
    public void openDashboardFor(User user) {
        if (user instanceof Patient) {
            patientPanel.openFor((Patient) user);
            showScreen(PATIENT);
        } else if (user instanceof Caregiver) {
            caregiverPanel.openFor((Caregiver) user);
            showScreen(CAREGIVER);
        }
    }

    /** Opens the health image upload screen for a caregiver (patient
     *  dropdown is limited to the caregiver's linked patients). Patients
     *  have no upload access - they view their history instead. */
    public void openHealthImagesFor(Caregiver c) {
        healthImagePanel.openFor(c);
        showScreen(HEALTH);
    }

    /** Opens the health image HISTORY screen for the logged-in patient. */
    public void openHealthHistoryFor(Patient p) {
        healthHistoryPanel.openFor(p);
        showScreen(HEALTH_HISTORY);
    }

    /** Opens the health image HISTORY screen for a caregiver (patient
     *  dropdown limited to their linked patients; ownership revalidated in
     *  the controller on every retrieval). */
    public void openHealthHistoryFor(Caregiver c) {
        healthHistoryPanel.openFor(c);
        showScreen(HEALTH_HISTORY);
    }

    /** Entry point for the GUI version. Console Main.java stays untouched. */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            GuiTheme.install();
            new GuiMain().frame.setVisible(true);
        });
    }

    /** Makes the frame visible (used after construction). */
    void show() {
        frame.setVisible(true);
    }
}
