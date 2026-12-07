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
 *
 * Palette: soft sage green + terracotta accent on warm off-white - modern,
 * calm and healthcare-appropriate. Font: Candara preferred, Aptos or
 * Trebuchet MS fallback, dialog sans-serif as last resort.
 * Pure UI - no business logic, no controller calls.
 */
public final class GuiTheme {

    // ---------- colour palette ----------
    public static final Color PRIMARY       = new Color(0x24, 0x3B, 0x35);  // primary dark green
    public static final Color PRIMARY_DARK  = new Color(0x24, 0x3B, 0x35);  // same as primary (dark anchor)
    public static final Color PRIMARY_LIGHT = new Color(0xDC, 0xE8, 0xE1);  // pale sage
    public static final Color BACKGROUND    = new Color(0xF7, 0xF5, 0xF0);  // warm off-white
    public static final Color CARD          = Color.WHITE;
    public static final Color ACCENT        = new Color(0xC7, 0x7D, 0x63);  // terracotta
    public static final Color SAGE          = new Color(0x8F, 0xA9, 0x9B);  // sage green
    public static final Color TEXT_DARK     = new Color(0x26, 0x33, 0x2F);
    public static final Color TEXT_MUTED    = new Color(0x74, 0x81, 0x7B);
    public static final Color BORDER        = new Color(0xE3, 0xE7, 0xE2);
    public static final Color SUCCESS       = new Color(0x24, 0x3B, 0x35);
    public static final Color ERROR         = new Color(0xC7, 0x7D, 0x63);
    public static final Color ERROR_LIGHT   = new Color(0xFA, 0xEF, 0xEB);

    // ---------- typography (Candara -> Aptos -> Trebuchet MS -> Dialog) ----------
    private static final String[] FONT_CANDIDATES = {"Candara", "Aptos", "Trebuchet MS"};

    private static String resolveFontName() {
        java.awt.GraphicsEnvironment env = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment();
        String[] available = env.getAvailableFontFamilyNames();
        for (String candidate : FONT_CANDIDATES) {
            for (String installed : available) {
                if (installed.equalsIgnoreCase(candidate)) {
                    return installed;
                }
            }
        }
        return "Dialog";   // always exists
    }

    private static final String FONT_NAME = resolveFontName();

    public static final Font TITLE_FONT  = new Font(FONT_NAME, Font.BOLD, 22);
    public static final Font HEADER_FONT = new Font(FONT_NAME, Font.BOLD, 16);
    public static final Font BODY_FONT   = new Font(FONT_NAME, Font.PLAIN, 13);
    public static final Font SMALL_FONT  = new Font(FONT_NAME, Font.PLAIN, 12);
    public static final Font BUTTON_FONT = new Font(FONT_NAME, Font.BOLD, 13);

    private static final int ARC = 14;   // corner radius for rounded components

    private GuiTheme() { }   // static-only class, never instantiated

    /** Applies system look-and-feel and default text-component styles. */
    public static void install() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // never crash the GUI over cosmetics
        }
        UIManager.put("OptionPane.messageFont", BODY_FONT);
        UIManager.put("OptionPane.buttonFont", BUTTON_FONT);
        UIManager.put("TextField.font", BODY_FONT);
        UIManager.put("PasswordField.font", BODY_FONT);
        UIManager.put("Label.font", BODY_FONT);
        UIManager.put("ComboBox.font", BODY_FONT);
        UIManager.put("OptionPane.background", BACKGROUND);
        UIManager.put("Panel.background", BACKGROUND);
    }

    // ---------- factory methods (one style, used by every screen) ----------

    /** Rounded white "card" panel, used as each screen's body. */
    public static JPanel card() {
        JPanel p = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(CARD);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC));
                g2.setColor(BORDER);
                g2.draw(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC));
                g2.dispose();
            }
        };
        p.setBackground(CARD);
        p.setOpaque(true);
        p.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        return p;
    }

    /**
     * Rounded white card with a preferred size (kept for compatibility with
     * existing screens). The size is a PREFERENCE, not a fixed bound, so
     * layouts can still grow or shrink the card inside a scroll pane.
     */
    public static JPanel card(int width, int height) {
        JPanel p = card();
        p.setPreferredSize(new Dimension(width, height));
        return p;
    }

    /** Primary button (dark green fill, white text). */
    public static JButton primaryButton(String text) {
        JButton b = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                // Disabled buttons are painted in muted sage - without this,
                // a disabled button looked identical to an enabled one and
                // clicks appeared to be ignored.
                g2.setColor(isEnabled() ? getBackground() : SAGE);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC));
                g2.dispose();
                super.paintComponent(g);   // text on top
            }
        };
        styleButton(b, PRIMARY, Color.WHITE);
        return b;
    }

    /**
     * Shared standard menu/action button (200 x 36, dark green, white centred
     * text) used by the dashboards AND the login/welcome choice buttons, so
     * every main action in the app has exactly the same size and style.
     */
    public static JButton menuButton(String text, java.awt.event.ActionListener onClick) {
        JButton b = primaryButton(text);
        b.setPreferredSize(new Dimension(200, 36));
        b.setMaximumSize(new Dimension(200, 36));
        b.setAlignmentX(javax.swing.JComponent.CENTER_ALIGNMENT);
        b.setHorizontalAlignment(JButton.CENTER);
        b.addActionListener(onClick);
        return b;
    }

    /** Accent button (terracotta fill) for the most important action on a screen. */
    public static JButton accentButton(String text) {
        JButton b = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        styleButton(b, ACCENT, Color.WHITE);
        return b;
    }

    /** Secondary (outline) button, e.g. "Back" or "Cancel". */
    public static JButton secondaryButton(String text) {
        JButton b = new JButton(text);
        styleButton(b, CARD, PRIMARY);
        b.setBackground(CARD);
        b.setOpaque(true);
        b.setContentAreaFilled(true);
        b.setBorderPainted(true);
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(BORDER, 1, true),
                        BorderFactory.createLineBorder(SAGE, 1, true)),
                BorderFactory.createEmptyBorder(6, 16, 6, 16)));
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
        b.setPreferredSize(new Dimension(170, 34));
        b.setBorder(BorderFactory.createEmptyBorder(6, 16, 6, 16));
    }

    /** Styled text field. */
    public static JTextField textField(int columns) {
        JTextField f = new JTextField(columns);
        f.setFont(BODY_FONT);
        f.setBackground(CARD);
        f.setForeground(TEXT_DARK);
        f.setCaretColor(TEXT_DARK);
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1, true),
                BorderFactory.createEmptyBorder(6, 9, 6, 9)));
        return f;
    }

    /** Styled password field. */
    public static JPasswordField passwordField(int columns) {
        JPasswordField f = new JPasswordField(columns);
        f.setFont(BODY_FONT);
        f.setBackground(CARD);
        f.setForeground(TEXT_DARK);
        f.setCaretColor(TEXT_DARK);
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1, true),
                BorderFactory.createEmptyBorder(6, 9, 6, 9)));
        return f;
    }

    /** Section title label. */
    public static JLabel title(String text) {
        JLabel l = new JLabel(text);
        l.setFont(TITLE_FONT);
        l.setForeground(TEXT_DARK);
        return l;
    }

    /** Smaller section header, e.g. "Medication Status" above a list. */
    public static JLabel header(String text) {
        JLabel l = new JLabel(text);
        l.setFont(HEADER_FONT);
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
