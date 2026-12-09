import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * Welcome / start screen styled in the Clinical Calm Bento UI.
 * Entry points: login (patient or caregiver), caregiver registration, and
 * Simulated Time Setting. Pure navigation via GuiMain.
 */
public class GuiWelcomePanel extends JPanel {

    private final GuiMain app;

    public GuiWelcomePanel(GuiMain app) {
        this.app = app;
        setOpaque(false);
        setLayout(new GridBagLayout());

        JPanel card = GuiTheme.card();
        card.setPreferredSize(new Dimension(440, 350));
        card.setMaximumSize(new Dimension(460, 380));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JLabel icon = new JLabel(GuiTheme.brandIcon());
        icon.setAlignmentX(CENTER_ALIGNMENT);
        card.add(Box.createVerticalStrut(6));
        card.add(icon);
        card.add(Box.createVerticalStrut(12));

        JLabel hello = GuiTheme.title("Welcome to Wivo");
        hello.setAlignmentX(CENTER_ALIGNMENT);
        card.add(hello);
        card.add(Box.createVerticalStrut(4));

        JLabel sub = GuiTheme.hint("Calm daily medication management and AI wellness guidance");
        sub.setAlignmentX(CENTER_ALIGNMENT);
        card.add(sub);
        card.add(Box.createVerticalStrut(24));

        JButton loginBtn = GuiTheme.macaronButton("Log in", GuiTheme.ButtonTone.PRIMARY_GREEN);
        loginBtn.setPreferredSize(new Dimension(260, 40));
        loginBtn.setMaximumSize(new Dimension(260, 40));
        loginBtn.setAlignmentX(CENTER_ALIGNMENT);
        loginBtn.addActionListener(e -> app.showScreen(GuiMain.LOGIN));
        card.add(loginBtn);
        card.add(Box.createVerticalStrut(12));

        JButton registerBtn = GuiTheme.macaronButton("Register Caregiver Account", GuiTheme.ButtonTone.LIGHT_LAVENDER);
        registerBtn.setPreferredSize(new Dimension(260, 40));
        registerBtn.setMaximumSize(new Dimension(260, 40));
        registerBtn.setAlignmentX(CENTER_ALIGNMENT);
        registerBtn.addActionListener(e -> app.showScreen(GuiMain.REGISTER));
        card.add(registerBtn);
        card.add(Box.createVerticalStrut(12));

        JButton simTimeBtn = GuiTheme.macaronButton("Simulated Time Setting", GuiTheme.ButtonTone.PASTEL_BLUE);
        simTimeBtn.setPreferredSize(new Dimension(260, 38));
        simTimeBtn.setMaximumSize(new Dimension(260, 38));
        simTimeBtn.setAlignmentX(CENTER_ALIGNMENT);
        simTimeBtn.addActionListener(e -> app.showScreen(GuiMain.SIMTIME));
        card.add(simTimeBtn);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.CENTER;
        add(card, gbc);
    }
}
