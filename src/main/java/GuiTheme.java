import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JPasswordField;
import javax.swing.UIManager;

/**
 * Shared look-and-feel for every GUI screen (GUI phase, Member 1).
 * One place for colours, fonts and reusable rounded components so the whole
 * team's screens look identical. Pure UI - no business logic, no controller
 * calls. All screens build their components through this kit.
 */
public final class GuiTheme {

    // ---------- colour palette (soft healthcare blue / white / neutrals) ----------
    public static final Color PRIMARY       = new Color(0x2E, 0x6D, 0xA4);  // soft blue
    public static final Color PRIMARY_DARK  = new Color(0x24, 0x56, 0x84);
    public static final Color PRIMARY_LIGHT = new Color(0xE8, 0xF1, 0xF8);  // pale blue
    public static final Color BACKGROUND    = new Color(0xF5, 0xF8, 0xFA);  // near-white
    public static final Color CARD          = Color.WHITE;
    public static final Color TEXT_DARK     = new Color(0x2C, 0x33, 0x3E);
    public static final Color TEXT_MUTED    = new Color(0x6B, 0x74, 0x80);
    public static final Color SUCCESS       = new Color(0x2E, 0x8B, 0x6E);
    public static final Color ERROR         = new Color(0xC0, 0x39, 0x2B);
    public static final Color ERROR_LIGHT   = new Color(0xFA, 0xEB, 0xE9);

    // ---------- typography ----------
    public static final Font TITLE_FONT  = new Font("Segoe UI", Font.BOLD, 24);
    public static final Font HEADER_FONT = new Font("Segoe UI", Font.BOLD, 17);
    public static final Font BODY_FONT   = new Font("Segoe UI", Font.PLAIN, 14);
    public static final Font SMALL_FONT  = new Font("Segoe UI", Font.PLAIN, 12);
    public static final Font BUTTON_FONT = new Font("Segoe UI", Font.BOLD, 14);

    private static final int ARC = 18;   // corner radius for rounded components

    private GuiTheme() { }   // static-only class, never instantiated

    /** Applies system look-and-feel and default text-component styles. */
    public static void install() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // fall back to the default metal look - never crash the GUI over cosmetics
        }
        UIManager.put("OptionPane.messageFont", BODY_FONT);
        UIManager.put("OptionPane.buttonFont", BUTTON_FONT);
        UIManager.put("TextField.font", BODY_FONT);
        UIManager.put("PasswordField.font", BODY_FONT);
        UIManager.put("Label.font", BODY_FONT);
        UIManager.put("ComboBox.font", BODY_FONT);
    }

    // ---------- factory methods (one style, used by every screen) ----------

    /** Rounded white "card" panel with soft border, used as each screen's body. */
    public static JPanel card(int width, int height) {
        JPanel p = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(CARD);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC));
                g2.dispose();
            }
        };
        p.setPreferredSize(new Dimension(width, height));
        p.setBackground(CARD);
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));
        return p;
    }

    /** Primary rounded button (soft blue). */
    public static JButton primaryButton(String text) {
        JButton b = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC));
                g2.dispose();
                super.paintComponent(g);   // text on top
            }
        };
        styleButton(b, PRIMARY, Color.WHITE);
        return b;
    }

    /** Secondary (outline) button, e.g. "Back" or "Cancel". */
    public static JButton secondaryButton(String text) {
        JButton b = new JButton(text);
        styleButton(b, CARD, PRIMARY_DARK);
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(PRIMARY, 1, true),
                BorderFactory.createEmptyBorder(8, 22, 8, 22)));
        return b;
    }

    private static void styleButton(JButton b, Color bg, Color fg) {
        b.setBackground(bg);
        b.setForeground(fg);
        b.setFont(BUTTON_FONT);
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        b.setOpaque(true);
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        b.setPreferredSize(new Dimension(220, 42));
        b.setBorder(BorderFactory.createEmptyBorder(8, 22, 8, 22));
    }

    /** Styled text field. */
    public static JTextField textField(int columns) {
        JTextField f = new JTextField(columns);
        f.setFont(BODY_FONT);
        f.setBackground(BACKGROUND);
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xC9, 0xD4, 0xDE), 1, true),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        return f;
    }

    /** Styled password field. */
    public static JPasswordField passwordField(int columns) {
        JPasswordField f = new JPasswordField(columns);
        f.setFont(BODY_FONT);
        f.setBackground(BACKGROUND);
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xC9, 0xD4, 0xDE), 1, true),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        return f;
    }

    /** Section title label. */
    public static JLabel title(String text) {
        JLabel l = new JLabel(text);
        l.setFont(TITLE_FONT);
        l.setForeground(TEXT_DARK);
        return l;
    }

    /** Field caption label. */
    public static JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(BODY_FONT);
        l.setForeground(TEXT_MUTED);
        return l;
    }

    /** Small hint text. */
    public static JLabel hint(String text) {
        JLabel l = new JLabel(text);
        l.setFont(SMALL_FONT);
        l.setForeground(TEXT_MUTED);
        return l;
    }
}
