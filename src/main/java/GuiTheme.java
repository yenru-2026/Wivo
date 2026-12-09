import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.UIManager;

/**
 * Shared look-and-feel for every GUI screen: Soft Minimalist Bento UI ("Clinical Calm").
 *
 * 60-30-10 Healthcare Palette:
 * - 60% Soft Neutral Canvas: #F5F7F6 background, #FFFFFF 20px rounded cards, #DFEAE7 borders
 * - 30% Calm Supporting Surfaces: #EEF4F3 soft mist, #1C2B33 / #556873 slate ink
 * - 10% Primary & Semantics: #0E747E Clinical Teal (primary actions), #247A5B Soft Sage (TAKEN),
 *   #A6600A Warm Amber (DUE/SKIPPED/notices), #B83E48 Muted Terracotta (MISSED/Emergency/urgent).
 * Typography: Single clean sans-serif (Inter -> Segoe UI -> Aptos -> SansSerif).
 * Pure UI - no business logic, no controller calls.
 */
public final class GuiTheme {

    // ---------- colour palette (Clinical Calm 60-30-10) ----------
    public static final Color PRIMARY       = new Color(0x0E, 0x74, 0x7E);  // Muted Clinical Teal (WCAG AA)
    public static final Color PRIMARY_DARK  = new Color(0x0A, 0x58, 0x60);  // Deep Clinical Teal anchor
    public static final Color PRIMARY_LIGHT = new Color(0xEE, 0xF4, 0xF3);  // Soft Mist supporting surface
    public static final Color BACKGROUND    = new Color(0xF5, 0xF7, 0xF6);  // Soft Neutral Canvas
    public static final Color CARD          = Color.WHITE;                  // Elevated Bento card
    public static final Color ACCENT        = new Color(0xB8, 0x3E, 0x48);  // Muted Terracotta (Emergency / Urgent)
    public static final Color SAGE          = new Color(0x8A, 0xA6, 0xA3);  // Soft muted teal-sage (disabled/outline)
    public static final Color TEXT_DARK     = new Color(0x1C, 0x2B, 0x33);  // Deep Slate Ink (no #000000 glare)
    public static final Color TEXT_MUTED    = new Color(0x55, 0x68, 0x73);  // Muted Slate Ink
    public static final Color BORDER        = new Color(0xDF, 0xEA, 0xE7);  // Subtle mist border
    public static final Color SUCCESS       = new Color(0x24, 0x7A, 0x5B);  // Soft Sage Green (TAKEN / Success)
    public static final Color SUCCESS_LIGHT = new Color(0xE8, 0xF4, 0xEE);  // Soft Sage tint
    public static final Color WARNING       = new Color(0xA6, 0x60, 0x0A);  // Warm Amber (DUE / SKIPPED / Notice)
    public static final Color WARNING_LIGHT = new Color(0xFE, 0xF4, 0xE6);  // Soft Amber tint
    public static final Color ERROR         = new Color(0xB8, 0x3E, 0x48);  // Muted Terracotta (MISSED / Urgent)
    public static final Color ERROR_LIGHT   = new Color(0xFC, 0xEE, 0xEF);  // Soft Terracotta tint

    // ---------- Macaron colour palette (green-dominant, coordinated soft pastels) ----------
    public enum ButtonTone {
        /** Dominant Wivo green-teal anchor: primary actions, Login, Submit, General Navigation. */
        PRIMARY_GREEN(new Color(0x0E, 0x74, 0x7E), new Color(0x0B, 0x60, 0x69), new Color(0x09, 0x4D, 0x54), null, Color.WHITE),
        /** Sage Green: Patient Management & Dose Confirmation. */
        SAGE_GREEN(new Color(0xCE, 0xE7, 0xD9), new Color(0xBC, 0xDF, 0xCB), new Color(0xA8, 0xD4, 0xBB), new Color(0xA6, 0xCF, 0xB9), new Color(0x19, 0x4A, 0x33)),
        /** Mint Green: Medication Management. */
        MINT_GREEN(new Color(0xC9, 0xED, 0xE6), new Color(0xB6, 0xE4, 0xDB), new Color(0xA1, 0xDA, 0xCF), new Color(0x9F, 0xD4, 0xCA), new Color(0x13, 0x4C, 0x46)),
        /** Pistachio Green: Stock Management & Inventory. */
        PISTACHIO(new Color(0xE2, 0xF0, 0xCB), new Color(0xD4, 0xE8, 0xB5), new Color(0xC3, 0xDD, 0x9C), new Color(0xBF, 0xD7, 0x9C), new Color(0x2F, 0x52, 0x18)),
        /** Soft Teal: Visual Health & Wellness. */
        SOFT_TEAL(new Color(0xCA, 0xE7, 0xEC), new Color(0xB6, 0xDC, 0xE3), new Color(0xA2, 0xD0, 0xD9), new Color(0x9E, 0xC9, 0xD1), new Color(0x11, 0x4A, 0x56)),
        /** Light Sage Green: AI TCM Health Assistant & TCM assessments. */
        LIGHT_SAGE(new Color(0xDA, 0xEF, 0xDC), new Color(0xC8, 0xE7, 0xCB), new Color(0xB5, 0xDC, 0xB9), new Color(0xB2, 0xD5, 0xB6), new Color(0x1D, 0x51, 0x2B)),
        /** Pastel Blue: Dose History, Dose Log & Reports. */
        PASTEL_BLUE(new Color(0xD5, 0xE7, 0xF8), new Color(0xC2, 0xDC, 0xF5), new Color(0xAE, 0xCE, 0xF0), new Color(0xAE, 0xCA, 0xE8), new Color(0x1B, 0x44, 0x6C)),
        /** Soft Peach: Alerts, Notifications, Habit Tips & Skip actions. */
        SOFT_PEACH(new Color(0xFC, 0xE3, 0xD3), new Color(0xF8, 0xD4, 0xBD), new Color(0xF3, 0xC3, 0xA6), new Color(0xEB, 0xC3, 0xAA), new Color(0x6D, 0x3B, 0x1A)),
        /** Light Lavender: User Management, Account, Alarm & Time Settings. */
        LIGHT_LAVENDER(new Color(0xE7, 0xDF, 0xF8), new Color(0xDA, 0xCE, 0xF4), new Color(0xCA, 0xBA, 0xED), new Color(0xC8, 0xBB, 0xE6), new Color(0x3D, 0x2C, 0x6B)),
        /** Pale Yellow: Informational / Secondary tools (Replace, Clear, Demo). */
        PALE_YELLOW(new Color(0xFB, 0xF0, 0xCA), new Color(0xF7, 0xE6, 0xB1), new Color(0xF0, 0xDA, 0x95), new Color(0xE5, 0xD4, 0x9C), new Color(0x65, 0x4B, 0x0B)),
        /** Dusty Pink / Muted Pastel Red: Emergency, Delete, Remove & Critical actions. */
        DUSTY_PINK(new Color(0xFA, 0xDA, 0xDE), new Color(0xF5, 0xC5, 0xCB), new Color(0xEE, 0xAE, 0xB6), new Color(0xE8, 0xB5, 0xBD), new Color(0x8E, 0x25, 0x34)),
        /** Neutral elevated white pill: Back, Cancel & Logout. */
        NEUTRAL(Color.WHITE, new Color(0xEE, 0xF4, 0xF3), new Color(0xE1, 0xEC, 0xEA), new Color(0xDF, 0xEA, 0xE7), new Color(0x1C, 0x2B, 0x33));

        public final Color fill;
        public final Color hover;
        public final Color pressed;
        public final Color border;
        public final Color text;

        ButtonTone(Color fill, Color hover, Color pressed, Color border, Color text) {
            this.fill = fill;
            this.hover = hover;
            this.pressed = pressed;
            this.border = border;
            this.text = text;
        }
    }

    // ---------- typography (Inter -> Segoe UI -> Aptos -> Trebuchet MS -> SansSerif) ----------
    private static final String[] FONT_CANDIDATES = {"Inter", "Segoe UI", "Aptos", "Trebuchet MS"};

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
        return "SansSerif";   // always exists
    }

    private static final String FONT_NAME = resolveFontName();

    public static final Font TITLE_FONT  = new Font(FONT_NAME, Font.BOLD, 22);
    public static final Font HEADER_FONT = new Font(FONT_NAME, Font.BOLD, 16);
    public static final Font BODY_FONT   = new Font(FONT_NAME, Font.PLAIN, 13);
    public static final Font SMALL_FONT  = new Font(FONT_NAME, Font.PLAIN, 12);
    public static final Font BUTTON_FONT = new Font(FONT_NAME, Font.BOLD, 13);

    private static final int ARC = 20;   // 20px rounded Bento cards & controls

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
        UIManager.put("OptionPane.background", CARD);
        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("OptionPane.messageForeground", TEXT_DARK);
        UIManager.put("Button.font", BUTTON_FONT);
        UIManager.put("ComboBox.background", CARD);
        UIManager.put("ComboBox.foreground", TEXT_DARK);
        UIManager.put("ScrollPane.background", BACKGROUND);
    }

    // ---------- factory methods (one style, used by every screen) ----------

    /** Rounded 20px white Bento "card" panel, used as each screen's modular card. */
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
        p.setBackground(BACKGROUND);
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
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

    /**
     * Centralised Caregiver-reference Macaron pill button.
     * Matches the Caregiver Main Page button shape, corner radius, typography,
     * padding, and smooth hover/pressed feedback across every screen and dialog.
     */
    public static JButton macaronButton(String text, ButtonTone tone) {
        final ButtonTone t = (tone == null) ? ButtonTone.PRIMARY_GREEN : tone;
        JButton b = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg;
                if (!isEnabled()) {
                    bg = PRIMARY_LIGHT;
                } else if (getModel().isPressed()) {
                    bg = t.pressed;
                } else if (getModel().isRollover()) {
                    bg = t.hover;
                } else {
                    bg = t.fill;
                }
                int arc = Math.min(getHeight(), 28);
                g2.setColor(bg);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, arc, arc));
                if (t.border != null || !isEnabled()) {
                    g2.setColor(isEnabled() ? t.border : BORDER);
                    g2.draw(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, arc, arc));
                }
                g2.dispose();
                setForeground(isEnabled() ? t.text : TEXT_MUTED);
                super.paintComponent(g);
            }
        };
        b.setBackground(t.fill);
        b.setForeground(t.text);
        b.setFont(new Font(FONT_NAME, Font.BOLD, 12));
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        b.setOpaque(false);
        b.setRolloverEnabled(true);
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        b.setPreferredSize(new Dimension(170, 38));
        b.setBorder(BorderFactory.createEmptyBorder(7, 16, 7, 16));
        return b;
    }

    /** Primary button (dominant Wivo green-teal pill with hover/pressed states). */
    public static JButton primaryButton(String text) {
        return macaronButton(text, ButtonTone.PRIMARY_GREEN);
    }

    /**
     * Shared standard menu/action button (200 x 38 pill) used across dashboards.
     */
    public static JButton menuButton(String text, java.awt.event.ActionListener onClick) {
        JButton b = primaryButton(text);
        b.setPreferredSize(new Dimension(200, 38));
        b.setMaximumSize(new Dimension(200, 38));
        b.setAlignmentX(javax.swing.JComponent.CENTER_ALIGNMENT);
        b.setHorizontalAlignment(JButton.CENTER);
        b.addActionListener(onClick);
        return b;
    }

    /** Accent button (Muted Pastel Rose / Dusty Pink) reserved for Emergency / Delete actions. */
    public static JButton accentButton(String text) {
        return macaronButton(text, ButtonTone.DUSTY_PINK);
    }

    /** Secondary (neutral white pill) button, e.g. "Back" or "Cancel". */
    public static JButton secondaryButton(String text) {
        return macaronButton(text, ButtonTone.NEUTRAL);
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

    // ---------- CalmBox / Bento UI primitives (pure Swing Graphics2D, no Collections) ----------

    /** Soft Mist (#EEF4F3) 16px rounded sub-card used for itemized medication rows. */
    public static JPanel softSubCard() {
        JPanel p = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(PRIMARY_LIGHT);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 16, 16));
                g2.setColor(BORDER);
                g2.draw(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 16, 16));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        return p;
    }

    /** Rounded pill status/tag badge (e.g. "Smart Pill Box", "Taken", "Next: 08:00"). */
    public static JLabel pillBadge(String text, Color bg, Color fg) {
        JLabel l = new JLabel(text, JLabel.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                int arc = getHeight();
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, arc, arc));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        l.setOpaque(false);
        l.setBackground(bg);
        l.setForeground(fg);
        l.setFont(new Font(FONT_NAME, Font.BOLD, 11));
        l.setBorder(BorderFactory.createEmptyBorder(4, 11, 4, 11));
        return l;
    }

    /** Capsule-shaped pill button matching the Caregiver reference pill with hover/pressed states. */
    public static JButton pillButton(String text, Color bg, Color fg, Color borderColor) {
        JButton b = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill;
                if (!isEnabled()) {
                    fill = PRIMARY_LIGHT;
                } else if (getModel().isPressed()) {
                    fill = darken(getBackground(), 18);
                } else if (getModel().isRollover()) {
                    fill = darken(getBackground(), 9);
                } else {
                    fill = getBackground();
                }
                int arc = Math.min(getHeight(), 28);
                g2.setColor(fill);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, arc, arc));
                if (borderColor != null) {
                    g2.setColor(borderColor);
                    g2.draw(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, arc, arc));
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        b.setBackground(bg);
        b.setForeground(fg);
        b.setFont(new Font(FONT_NAME, Font.BOLD, 12));
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        b.setOpaque(false);
        b.setRolloverEnabled(true);
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createEmptyBorder(7, 15, 7, 15));
        return b;
    }

    private static Color darken(Color c, int delta) {
        return new Color(
                Math.max(0, c.getRed() - delta),
                Math.max(0, c.getGreen() - delta),
                Math.max(0, c.getBlue() - delta));
    }

    /** 4-compartment rounded Smart Pill Box brand icon (40x40). */
    public static Icon brandIcon() {
        return new Icon() {
            @Override
            public int getIconWidth() { return 38; }
            @Override
            public int getIconHeight() { return 38; }
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.translate(x, y);
                g2.setColor(new Color(0xE1, 0xF0, 0xEF));
                g2.fill(new RoundRectangle2D.Double(0, 0, 37, 37, 12, 12));
                g2.setColor(PRIMARY);
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(new RoundRectangle2D.Double(10, 10, 17, 17, 5, 5));
                g2.drawLine(18, 10, 18, 27);
                g2.drawLine(10, 18, 27, 18);
                g2.dispose();
            }
        };
    }

    /** Circular adherence progress ring (e.g. "2/5") for the Today's Rhythm Bento card. */
    public static JComponent progressRing(int completed, int total) {
        JComponent ring = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int pad = 8;
                int d = Math.min(getWidth(), getHeight()) - pad * 2;
                int ox = (getWidth() - d) / 2;
                int oy = (getHeight() - d) / 2;

                g2.setStroke(new BasicStroke(7.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.setColor(PRIMARY_LIGHT);
                g2.drawOval(ox, oy, d, d);

                if (total > 0 && completed > 0) {
                    double angle = -360.0 * Math.min(1.0, (double) completed / total);
                    g2.setColor(PRIMARY);
                    g2.draw(new Arc2D.Double(ox, oy, d, d, 90, angle, Arc2D.OPEN));
                }

                String text = completed + "/" + total;
                g2.setFont(new Font(FONT_NAME, Font.BOLD, 15));
                g2.setColor(TEXT_DARK);
                FontMetrics fm = g2.getFontMetrics();
                int tx = (getWidth() - fm.stringWidth(text)) / 2;
                int ty = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(text, tx, ty);
                g2.dispose();
            }
        };
        ring.setPreferredSize(new Dimension(88, 88));
        ring.setMinimumSize(new Dimension(88, 88));
        ring.setMaximumSize(new Dimension(88, 88));
        ring.setOpaque(false);
        return ring;
    }

    /** Shared Clinical Calm secondary-page header with consistent left-aligned Back pill. */
    public static JPanel pageHeader(JLabel titleLabel, String subtitle,
                                    String backText, java.awt.event.ActionListener onBack) {
        JPanel wrap = new JPanel(new java.awt.BorderLayout(12, 0));
        wrap.setOpaque(false);
        wrap.setMaximumSize(new Dimension(680, 66));
        wrap.setAlignmentX(Component.CENTER_ALIGNMENT);

        if (onBack != null) {
            JButton backPill = pillButton(
                    (backText == null || backText.isEmpty()) ? "<  Back" : backText,
                    CARD, TEXT_DARK, BORDER);
            backPill.addActionListener(onBack);
            JPanel left = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 6));
            left.setOpaque(false);
            left.add(backPill);
            wrap.add(left, java.awt.BorderLayout.WEST);
        }

        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new javax.swing.BoxLayout(center, javax.swing.BoxLayout.Y_AXIS));
        titleLabel.setFont(TITLE_FONT);
        titleLabel.setForeground(TEXT_DARK);
        titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        center.add(titleLabel);
        if (subtitle != null && !subtitle.isEmpty()) {
            JLabel sub = hint(subtitle);
            sub.setAlignmentX(Component.LEFT_ALIGNMENT);
            center.add(javax.swing.Box.createVerticalStrut(2));
            center.add(sub);
        }
        wrap.add(center, java.awt.BorderLayout.CENTER);
        return wrap;
    }

    /** Convenience overload creating its own JLabel for static page titles. */
    public static JPanel pageHeader(String title, String subtitle,
                                    String backText, java.awt.event.ActionListener onBack) {
        return pageHeader(new JLabel(title), subtitle, backText, onBack);
    }

    /** Smooth rounded horizontal bar for the Compartment Stock Bento card. */
    public static JComponent stockBar(int stock, int maxScale, boolean lowStock) {
        return horizontalBar(stock, maxScale, lowStock ? WARNING : PRIMARY, stock > 0);
    }

    /** Smooth rounded horizontal bar with custom semantic colour (used by By Category & Stock). */
    public static JComponent horizontalBar(int value, int max, Color fillColor, boolean minDotWhenNonZero) {
        JComponent bar = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = 8;
                int y = (getHeight() - h) / 2;
                g2.setColor(CARD);
                g2.fill(new RoundRectangle2D.Double(0, y, w, h, h, h));
                g2.setColor(BORDER);
                g2.draw(new RoundRectangle2D.Double(0, y, w - 1, h, h, h));
                double frac = (max <= 0) ? 0.0 : Math.min(1.0, Math.max(0.0, (double) value / max));
                int fw = (value > 0 && minDotWhenNonZero)
                        ? Math.max(10, (int) Math.round(w * frac))
                        : (int) Math.round(w * frac);
                if (fw > 0) {
                    g2.setColor(fillColor);
                    g2.fill(new RoundRectangle2D.Double(0, y, fw, h, h, h));
                }
                g2.dispose();
            }
        };
        bar.setPreferredSize(new Dimension(480, 12));
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 12));
        bar.setOpaque(false);
        return bar;
    }

    /**
     * Shared aspect-ratio-preserving image scaler (reused across Health Images,
     * Health Image History, and AI TCM panels to avoid duplicate scaling code).
     */
    public static BufferedImage scaleImageToFit(BufferedImage img, int maxW, int maxH) {
        int iw = img.getWidth();
        int ih = img.getHeight();
        int w;
        int h;
        if ((double) iw / maxW > (double) ih / maxH) {
            w = maxW;
            h = Math.max(1, (int) Math.round((double) ih * maxW / iw));
        } else {
            h = maxH;
            w = Math.max(1, (int) Math.round((double) iw * maxH / ih));
        }
        BufferedImage scaled = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(img, 0, 0, w, h, null);
        g.dispose();
        return scaled;
    }
}
