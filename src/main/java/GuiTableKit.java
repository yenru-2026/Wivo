import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * Shared Clinical Calm Bento JTable factory.
 *
 * Centralises table styling across Medicine Stock, Alerts, Caregiver Dose Log,
 * and Patient Dose History so every table in Wivo matches the Soft Minimalist
 * Bento UI ("Clinical Calm") design language:
 *   - Header: Soft Mist #EEF4F3 with Deep Slate Ink #1C2B33 bold labels
 *   - Rows:   36px airy height, white / #F5F7F6 subtle zebra striping, #1C2B33 text
 *   - Selected row: soft clinical teal tint #E1F0EF, Clinical Teal #0E747E text
 *   - Status pills: Soft Sage (TAKEN / In Stock), Warm Amber (DUE / SKIPPED / Low Stock),
 *     Muted Terracotta (MISSED / Out of Stock)
 *
 * Uses no Java Collections.
 */
public final class GuiTableKit {

    private static final Color SELECT_BG = new Color(0xE1, 0xF0, 0xEF);

    private GuiTableKit() { }

    /** Read-only model with the given column headers. */
    public static DefaultTableModel readOnlyModel(Object[] columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    /** Builds a fully styled Clinical Calm table (call BEFORE assigning column renderers). */
    public static JTable styledTable(DefaultTableModel model) {
        JTable table = new JTable(model);
        table.setFont(GuiTheme.BODY_FONT);
        table.setForeground(GuiTheme.TEXT_DARK);
        table.setBackground(GuiTheme.CARD);
        table.setRowHeight(36);
        table.setGridColor(GuiTheme.BORDER);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setSelectionBackground(SELECT_BG);
        table.setSelectionForeground(GuiTheme.PRIMARY_DARK);
        table.getTableHeader().setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.BOLD, 12));
        table.getTableHeader().setBackground(GuiTheme.PRIMARY_LIGHT);
        table.getTableHeader().setForeground(GuiTheme.TEXT_DARK);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(100, 36));
        table.getTableHeader().setDefaultRenderer(new HeaderRenderer());
        table.setAutoCreateRowSorter(false);
        table.setFillsViewportHeight(true);
        return table;
    }

    /** Applies Clinical Calm zebra renderers to ALL columns (optionally centred). */
    public static void zebraAllColumns(JTable table, boolean centreAll) {
        for (int col = 0; col < table.getColumnCount(); col++) {
            ZebraRenderer r = new ZebraRenderer();
            if (centreAll) {
                r.setHorizontalAlignment(JLabel.CENTER);
            }
            table.getColumnModel().getColumn(col).setCellRenderer(r);
        }
    }

    /** Scroll pane in Clinical Calm card style. */
    public static JScrollPane cardScroll(JTable table) {
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(GuiTheme.BORDER, 1, true));
        scroll.setBackground(GuiTheme.CARD);
        scroll.getViewport().setBackground(GuiTheme.CARD);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    // ---------- renderers ----------

    /** Soft Mist table header with Slate Ink bold text and subtle bottom border. */
    public static class HeaderRenderer extends DefaultTableCellRenderer {
        public HeaderRenderer() {
            setHorizontalAlignment(JLabel.CENTER);
            setOpaque(true);
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value,
                boolean selected, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, value, selected, focus, row, col);
            setBackground(GuiTheme.PRIMARY_LIGHT);
            setForeground(GuiTheme.TEXT_DARK);
            setFont(new Font(GuiTheme.BODY_FONT.getName(), Font.BOLD, 12));
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, GuiTheme.BORDER),
                    BorderFactory.createEmptyBorder(8, 10, 8, 10)));
            return this;
        }
    }

    /** Subtle Clinical Calm zebra striping: pure white / #F5F7F6 off-white. */
    public static class ZebraRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object value,
                boolean selected, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, value, selected, focus, row, col);
            if (selected) {
                setBackground(SELECT_BG);
                setForeground(GuiTheme.PRIMARY_DARK);
            } else {
                setBackground(row % 2 == 0 ? GuiTheme.CARD : GuiTheme.BACKGROUND);
                setForeground(GuiTheme.TEXT_DARK);
            }
            setFont(GuiTheme.BODY_FONT);
            setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
            return this;
        }
    }

    /** Semantic status capsule pill renderer matching Clinical Calm colours. */
    public static class StatusRenderer extends DefaultTableCellRenderer {
        private Color pillBackground;
        private Color pillText;
        private Color rowBackground;

        public StatusRenderer() {
            setHorizontalAlignment(JLabel.CENTER);
            setOpaque(false);
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value,
                boolean selected, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, value, selected, focus, row, col);
            String s = value == null ? "" : value.toString();
            if ("TAKEN".equalsIgnoreCase(s) || "In Stock".equalsIgnoreCase(s)) {
                pillBackground = GuiTheme.SUCCESS_LIGHT;
                pillText = GuiTheme.SUCCESS;
            } else if ("SKIPPED".equalsIgnoreCase(s) || "DUE".equalsIgnoreCase(s)
                    || "Low Stock".equalsIgnoreCase(s)) {
                pillBackground = GuiTheme.WARNING_LIGHT;
                pillText = GuiTheme.WARNING;
            } else if ("MISSED".equalsIgnoreCase(s) || "Out of Stock".equalsIgnoreCase(s)) {
                pillBackground = GuiTheme.ERROR_LIGHT;
                pillText = GuiTheme.ERROR;
            } else {
                pillBackground = GuiTheme.PRIMARY_LIGHT;
                pillText = GuiTheme.TEXT_MUTED;
            }
            rowBackground = selected ? SELECT_BG
                    : (row % 2 == 0 ? GuiTheme.CARD : GuiTheme.BACKGROUND);
            setFont(new Font(GuiTheme.SMALL_FONT.getName(), Font.BOLD, 11));
            setText(" " + s + " ");
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(rowBackground);
            g2.fillRect(0, 0, getWidth(), getHeight());
            if (pillBackground != null) {
                int h = getHeight() - 10;
                g2.setColor(pillBackground);
                g2.fillRoundRect(8, 5, getWidth() - 16, h, h, h);
            }
            g2.dispose();
            setForeground(pillText);
            super.paintComponent(g);
        }
    }
}
