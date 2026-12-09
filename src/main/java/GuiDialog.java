import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.KeyEvent;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * Centralised Clinical Calm Bento modal dialog utility for Wivo.
 *
 * Replaces every default Java Swing JOptionPane across the entire application
 * so all warnings, errors, successes, confirmations, input prompts, and forms
 * share Wivo's exact Soft Minimalist Bento UI, custom vector icons, Macaron
 * pill buttons, typography, spacing, and borders.
 *
 * Uses zero Java Collections.
 */
public final class GuiDialog {

    public enum Kind {
        INFO, SUCCESS, WARNING, ERROR, QUESTION
    }

    private GuiDialog() { }

    // ==================== MESSAGE DIALOGS ====================

    public static void showInfo(Component parent, String title, String message) {
        showMessage(parent, Kind.INFO, title, message, "OK", GuiTheme.ButtonTone.PRIMARY_GREEN);
    }

    public static void showSuccess(Component parent, String title, String message) {
        showMessage(parent, Kind.SUCCESS, title, message, "OK", GuiTheme.ButtonTone.SAGE_GREEN);
    }

    public static void showWarning(Component parent, String title, String message) {
        showMessage(parent, Kind.WARNING, title, message, "OK", GuiTheme.ButtonTone.SOFT_PEACH);
    }

    public static void showError(Component parent, String title, String message) {
        showMessage(parent, Kind.ERROR, title, message, "OK", GuiTheme.ButtonTone.DUSTY_PINK);
    }

    private static void showMessage(Component parent, Kind kind, String title, String message,
                                    String okLabel, GuiTheme.ButtonTone okTone) {
        JDialog dialog = createBaseDialog(parent, title);
        JPanel root = createRootPanel();
        JPanel card = createCardShell(kind, title, message);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        JButton okBtn = GuiTheme.macaronButton(okLabel, okTone);
        okBtn.setPreferredSize(new Dimension(110, 36));
        okBtn.addActionListener(e -> dialog.dispose());
        footer.add(okBtn);
        card.add(footer, BorderLayout.SOUTH);

        root.add(card, BorderLayout.CENTER);
        finishAndShow(dialog, root, okBtn, parent);
    }

    // ==================== CONFIRMATION & CHOICE DIALOGS ====================

    /**
     * Shows a confirmation dialog returning true only if the user clicks the confirm button.
     * When danger is true (e.g. Delete), uses Muted Pastel Red / Dusty Pink styling.
     */
    public static boolean showConfirm(Component parent, String title, String message,
                                      String confirmLabel, String cancelLabel, boolean danger) {
        final boolean[] accepted = new boolean[]{false};
        JDialog dialog = createBaseDialog(parent, title);
        JPanel root = createRootPanel();
        JPanel card = createCardShell(danger ? Kind.WARNING : Kind.QUESTION, title, message);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);
        JButton cancelBtn = GuiTheme.macaronButton(
                cancelLabel == null ? "Cancel" : cancelLabel, GuiTheme.ButtonTone.NEUTRAL);
        cancelBtn.setPreferredSize(new Dimension(110, 36));
        cancelBtn.addActionListener(e -> dialog.dispose());

        JButton confirmBtn = GuiTheme.macaronButton(
                confirmLabel == null ? "Confirm" : confirmLabel,
                danger ? GuiTheme.ButtonTone.DUSTY_PINK : GuiTheme.ButtonTone.PRIMARY_GREEN);
        confirmBtn.setPreferredSize(new Dimension(Math.max(120, confirmLabel.length() * 9 + 36), 36));
        confirmBtn.addActionListener(e -> {
            accepted[0] = true;
            dialog.dispose();
        });

        footer.add(cancelBtn);
        footer.add(confirmBtn);
        card.add(footer, BorderLayout.SOUTH);

        root.add(card, BorderLayout.CENTER);
        finishAndShow(dialog, root, confirmBtn, parent);
        return accepted[0];
    }

    /** Two-option warning/choice dialog (e.g. Try Demo Mode vs Close). */
    public static boolean showChoice(Component parent, String title, String message,
                                     String primaryLabel, String secondaryLabel) {
        final boolean[] pickedPrimary = new boolean[]{false};
        JDialog dialog = createBaseDialog(parent, title);
        JPanel root = createRootPanel();
        JPanel card = createCardShell(Kind.WARNING, title, message);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);
        JButton secondaryBtn = GuiTheme.macaronButton(secondaryLabel, GuiTheme.ButtonTone.NEUTRAL);
        secondaryBtn.setPreferredSize(new Dimension(Math.max(100, secondaryLabel.length() * 9 + 32), 36));
        secondaryBtn.addActionListener(e -> dialog.dispose());

        JButton primaryBtn = GuiTheme.macaronButton(primaryLabel, GuiTheme.ButtonTone.LIGHT_SAGE);
        primaryBtn.setPreferredSize(new Dimension(Math.max(150, primaryLabel.length() * 8 + 40), 36));
        primaryBtn.addActionListener(e -> {
            pickedPrimary[0] = true;
            dialog.dispose();
        });

        footer.add(secondaryBtn);
        footer.add(primaryBtn);
        card.add(footer, BorderLayout.SOUTH);

        root.add(card, BorderLayout.CENTER);
        finishAndShow(dialog, root, primaryBtn, parent);
        return pickedPrimary[0];
    }

    // ==================== INPUT & FORM DIALOGS ====================

    /** Shows a styled single-field input dialog (returns entered text, or null if cancelled). */
    public static String showInput(Component parent, String title, String message,
                                   String initialValue, String submitLabel) {
        final String[] result = new String[]{null};
        JDialog dialog = createBaseDialog(parent, title);
        JPanel root = createRootPanel();
        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(0, 14));

        card.add(buildHeader(Kind.QUESTION, title), BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        JTextArea msgArea = createMessageArea(message);
        msgArea.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(msgArea);
        body.add(Box.createVerticalStrut(10));

        JTextField inputField = GuiTheme.textField(20);
        if (initialValue != null) {
            inputField.setText(initialValue);
        }
        inputField.setMaximumSize(new Dimension(380, 36));
        inputField.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(inputField);
        card.add(body, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);
        JButton cancelBtn = GuiTheme.macaronButton("Cancel", GuiTheme.ButtonTone.NEUTRAL);
        cancelBtn.setPreferredSize(new Dimension(110, 36));
        cancelBtn.addActionListener(e -> dialog.dispose());

        JButton submitBtn = GuiTheme.macaronButton(
                submitLabel == null ? "Confirm" : submitLabel, GuiTheme.ButtonTone.MINT_GREEN);
        submitBtn.setPreferredSize(new Dimension(130, 36));
        submitBtn.addActionListener(e -> {
            result[0] = inputField.getText();
            dialog.dispose();
        });

        footer.add(cancelBtn);
        footer.add(submitBtn);
        card.add(footer, BorderLayout.SOUTH);

        root.add(card, BorderLayout.CENTER);
        finishAndShow(dialog, root, submitBtn, parent);
        return result[0];
    }

    /** Shows a styled modal form dialog wrapping any custom Swing form component. */
    public static boolean showForm(Component parent, String title, String subtitle,
                                   JComponent formContent, String submitLabel,
                                   String cancelLabel, GuiTheme.ButtonTone submitTone) {
        final boolean[] submitted = new boolean[]{false};
        JDialog dialog = createBaseDialog(parent, title);
        JPanel root = createRootPanel();
        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(0, 14));

        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        JPanel titleRow = buildHeader(Kind.INFO, title);
        titleRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        head.add(titleRow);
        if (subtitle != null && !subtitle.isEmpty()) {
            head.add(Box.createVerticalStrut(4));
            JLabel sub = GuiTheme.hint(subtitle);
            sub.setAlignmentX(Component.LEFT_ALIGNMENT);
            head.add(sub);
        }
        card.add(head, BorderLayout.NORTH);

        formContent.setOpaque(false);
        card.add(formContent, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);
        JButton cancelBtn = GuiTheme.macaronButton(
                cancelLabel == null ? "Cancel" : cancelLabel, GuiTheme.ButtonTone.NEUTRAL);
        cancelBtn.setPreferredSize(new Dimension(110, 36));
        cancelBtn.addActionListener(e -> dialog.dispose());

        JButton submitBtn = GuiTheme.macaronButton(
                submitLabel == null ? "Save" : submitLabel,
                submitTone == null ? GuiTheme.ButtonTone.PRIMARY_GREEN : submitTone);
        submitBtn.setPreferredSize(new Dimension(Math.max(130, submitLabel.length() * 9 + 36), 36));
        submitBtn.addActionListener(e -> {
            submitted[0] = true;
            dialog.dispose();
        });

        footer.add(cancelBtn);
        footer.add(submitBtn);
        card.add(footer, BorderLayout.SOUTH);

        root.add(card, BorderLayout.CENTER);
        finishAndShow(dialog, root, submitBtn, parent);
        return submitted[0];
    }

    // ==================== INTERNAL BUILDERS & WINDOW CENTERING ====================

    /**
     * Resolves the active top-level Window (JFrame or JDialog) for any child
     * component, avoiding scrolled JPanels whose virtual bounds skew positioning.
     */
    public static Window resolveOwnerWindow(Component parent) {
        if (parent instanceof Window) {
            return (Window) parent;
        }
        if (parent != null) {
            Window ancestor = SwingUtilities.getWindowAncestor(parent);
            if (ancestor != null) {
                return ancestor;
            }
        }
        Window[] windows = Window.getWindows();
        for (int i = windows.length - 1; i >= 0; i--) {
            if (windows[i].isShowing() && windows[i].isActive()) {
                return windows[i];
            }
        }
        for (int i = windows.length - 1; i >= 0; i--) {
            if (windows[i].isShowing()) {
                return windows[i];
            }
        }
        return null;
    }

    /**
     * Centres a dialog horizontally and vertically over the owning top-level
     * application window (never over a scrolled child panel), clamped cleanly
     * inside the visible screen work area.
     */
    public static void centerOnOwner(Window dialog, Component parent) {
        Window owner = resolveOwnerWindow(parent);
        if (owner != null && owner.isShowing()) {
            Rectangle ob = owner.getBounds();
            int x = ob.x + (ob.width - dialog.getWidth()) / 2;
            int y = ob.y + (ob.height - dialog.getHeight()) / 2;

            GraphicsConfiguration gc = owner.getGraphicsConfiguration();
            if (gc != null) {
                Rectangle sb = gc.getBounds();
                Insets ins = Toolkit.getDefaultToolkit().getScreenInsets(gc);
                int minX = sb.x + ins.left + 8;
                int minY = sb.y + ins.top + 8;
                int maxX = sb.x + sb.width - ins.right - dialog.getWidth() - 8;
                int maxY = sb.y + sb.height - ins.bottom - dialog.getHeight() - 8;
                if (maxX >= minX) {
                    x = Math.max(minX, Math.min(x, maxX));
                }
                if (maxY >= minY) {
                    y = Math.max(minY, Math.min(y, maxY));
                }
            }
            dialog.setLocation(x, y);
        } else {
            dialog.setLocationRelativeTo(owner);
        }
    }

    private static JDialog createBaseDialog(Component parent, String title) {
        Window owner = resolveOwnerWindow(parent);
        JDialog dialog = new JDialog(owner, title == null ? "Wivo" : title,
                JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setResizable(false);
        return dialog;
    }

    private static JPanel createRootPanel() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(GuiTheme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        return root;
    }

    private static JPanel createCardShell(Kind kind, String title, String message) {
        JPanel card = GuiTheme.card();
        card.setLayout(new BorderLayout(0, 14));
        card.add(buildHeader(kind, title), BorderLayout.NORTH);
        card.add(createMessageArea(message), BorderLayout.CENTER);
        return card;
    }

    private static JPanel buildHeader(Kind kind, String title) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        row.setOpaque(false);
        row.add(new JLabel(createDialogIcon(kind)));
        JLabel titleLbl = new JLabel(title == null ? "Notice" : title);
        titleLbl.setFont(new Font(GuiTheme.HEADER_FONT.getName(), Font.BOLD, 16));
        titleLbl.setForeground(GuiTheme.TEXT_DARK);
        row.add(titleLbl);
        return row;
    }

    private static JTextArea createMessageArea(String message) {
        JTextArea area = new JTextArea(message == null ? "" : message);
        area.setEditable(false);
        area.setFocusable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setColumns(34);
        area.setFont(GuiTheme.BODY_FONT);
        area.setForeground(GuiTheme.TEXT_DARK);
        area.setBackground(GuiTheme.CARD);
        area.setOpaque(false);
        area.setBorder(BorderFactory.createEmptyBorder(2, 4, 4, 4));
        area.setSize(new Dimension(370, Short.MAX_VALUE));
        return area;
    }

    private static void finishAndShow(JDialog dialog, JPanel root, JButton defaultBtn, Component parent) {
        dialog.setContentPane(root);
        if (defaultBtn != null) {
            dialog.getRootPane().setDefaultButton(defaultBtn);
        }
        dialog.getRootPane().registerKeyboardAction(
                e -> dialog.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.pack();
        Dimension sz = dialog.getSize();
        int w = Math.max(430, Math.min(580, sz.width + 16));
        int h = Math.max(200, sz.height + 24);
        dialog.setSize(w, h);
        centerOnOwner(dialog, parent);
        dialog.setVisible(true);
    }

    /** Crisp Clinical Calm circular vector icons (Success, Warning, Error, Info, Question). */
    public static Icon createDialogIcon(Kind kind) {
        return new Icon() {
            @Override
            public int getIconWidth() { return 34; }

            @Override
            public int getIconHeight() { return 34; }

            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.translate(x, y);

                Color circleBg;
                Color fg;
                if (kind == Kind.SUCCESS) {
                    circleBg = GuiTheme.SUCCESS_LIGHT;
                    fg = GuiTheme.SUCCESS;
                } else if (kind == Kind.WARNING) {
                    circleBg = GuiTheme.WARNING_LIGHT;
                    fg = GuiTheme.WARNING;
                } else if (kind == Kind.ERROR) {
                    circleBg = GuiTheme.ERROR_LIGHT;
                    fg = GuiTheme.ERROR;
                } else if (kind == Kind.QUESTION) {
                    circleBg = GuiTheme.ButtonTone.LIGHT_LAVENDER.fill;
                    fg = GuiTheme.ButtonTone.LIGHT_LAVENDER.text;
                } else {
                    circleBg = new Color(0xE1, 0xF0, 0xEF);
                    fg = GuiTheme.PRIMARY;
                }

                g2.setColor(circleBg);
                g2.fillOval(1, 1, 32, 32);
                g2.setColor(fg);
                g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

                if (kind == Kind.SUCCESS) {
                    g2.drawLine(10, 17, 15, 22);
                    g2.drawLine(15, 22, 24, 12);
                } else if (kind == Kind.WARNING) {
                    g2.drawLine(17, 10, 17, 19);
                    g2.fillOval(15, 22, 4, 4);
                } else if (kind == Kind.ERROR) {
                    g2.drawLine(12, 12, 22, 22);
                    g2.drawLine(22, 12, 12, 22);
                } else if (kind == Kind.QUESTION) {
                    g2.setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.BOLD, 17));
                    g2.drawString("?", 13, 23);
                } else {
                    g2.fillOval(15, 10, 4, 4);
                    g2.drawLine(17, 16, 17, 24);
                }
                g2.dispose();
            }
        };
    }
}
