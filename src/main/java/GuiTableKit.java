import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * Shared Soft Sage JTable factory (GUI phase).
 *
 * One place for the table look used by the Medicine Stock, Alerts and
 * Dose Log screens, so every table in the app stays identical:
 *   header: deep green #243B35, white bold text
 *   rows:   white / warm off-white #F7F5F0 zebra striping, text #26332F
 *   selected row: pale sage #DCE8E1, deep green text
 *   grid/borders: soft grey #E3E7E2
 * All colours are applied explicitly on components and renderers, so no
 * UIManager / look-and-feel default can override them.
 * Pure presentation - no data logic.
 */
public final class GuiTableKit {

    private GuiTableKit() { }   // static-only

    /** Read-only model with the given column headers. */
    public static DefaultTableModel readOnlyModel(Object[] columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    /** Builds a fully styled table (call BEFORE assigning column renderers). */
    public static JTable styledTable(DefaultTableModel model) {
        JTable table = new JTable(model);
        table.setFont(GuiTheme.BODY_FONT);
        table.setForeground(new Color(0x26, 0x33, 0x2F));
        table.setBackground(Color.WHITE);
        table.setRowHeight(26);
        table.setGridColor(new Color(0xE3, 0xE7, 0xE2));
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setSelectionBackground(new Color(0xDC, 0xE8, 0xE1));
        table.setSelectionForeground(new Color(0x24, 0x3B, 0x35));
        table.getTableHeader().setFont(GuiTheme.BUTTON_FONT);
        table.getTableHeader().setBackground(new Color(0x24, 0x3B, 0x35));
        table.getTableHeader().setForeground(Color.WHITE);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setDefaultRenderer(new HeaderRenderer());
        table.setAutoCreateRowSorter(false);
        table.setFillsViewportHeight(true);
        return table;
    }

    /** Applies zebra renderers to ALL columns (optionally centred). */
    public static void zebraAllColumns(JTable table, boolean centreAll) {
        for (int col = 0; col < table.getColumnCount(); col++) {
            ZebraRenderer r = new ZebraRenderer();
            if (centreAll) {
                r.setHorizontalAlignment(JLabel.CENTER);
            }
            table.getColumnModel().getColumn(col).setCellRenderer(r);
        }
    }

    /** Scroll pane in card style. */
    public static JScrollPane cardScroll(JTable table) {
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(new Color(0xE3, 0xE7, 0xE2), 1, true));
        scroll.setBackground(Color.WHITE);
        scroll.getViewport().setBackground(Color.WHITE);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    // ---------- renderers ----------

    /** Deep-green header, white bold, centred - explicit so no LaF overrides it. */
    public static class HeaderRenderer extends DefaultTableCellRenderer {
        public HeaderRenderer() {
            setHorizontalAlignment(JLabel.CENTER);
            setOpaque(true);
        }
        @Override
        public Component getTableCellRendererComponent(JTable t, Object value,
                boolean selected, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, value, selected, focus, row, col);
            setBackground(new Color(0x24, 0x3B, 0x35));
            setForeground(Color.WHITE);
            setFont(GuiTheme.BUTTON_FONT);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 1, new Color(0x24, 0x3B, 0x35)),
                    BorderFactory.createEmptyBorder(6, 8, 6, 8)));
            return this;
        }
    }

    /** Zebra striping: white / warm off-white, dark charcoal-green text;
     *  pale sage + deep green when selected. */
    public static class ZebraRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object value,
                boolean selected, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, value, selected, focus, row, col);
            if (selected) {
                setBackground(new Color(0xDC, 0xE8, 0xE1));
                setForeground(new Color(0x24, 0x3B, 0x35));
            } else {
                setBackground(row % 2 == 0 ? Color.WHITE : new Color(0xF7, 0xF5, 0xF0));
                setForeground(new Color(0x26, 0x33, 0x2F));
            }
            setFont(GuiTheme.BODY_FONT);
            return this;
        }
    }

    /** Status column renderer: rounded colour-filled pill, always readable. */
    public static class StatusRenderer extends DefaultTableCellRenderer {
        public StatusRenderer() {
            setHorizontalAlignment(JLabel.CENTER);
            setOpaque(false);
        }
        @Override
        public Component getTableCellRendererComponent(JTable t, Object value,
                boolean selected, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, value, selected, focus, row, col);
            String s = value == null ? "" : value.toString();
            if (s.equals("TAKEN") || s.equals("In Stock")) {
                pillBackground = new Color(0x8F, 0xA9, 0x9B);   // sage
                pillText = new Color(0x24, 0x3B, 0x35);         // dark readable text
            } else if (s.equals("SKIPPED") || s.equals("Low Stock")) {
                pillBackground = new Color(0xC7, 0x7D, 0x63);   // terracotta
                pillText = Color.WHITE;
            } else if (s.equals("MISSED") || s.equals("Out of Stock")) {
                pillBackground = new Color(0x8B, 0x4A, 0x37);   // dark terracotta
                pillText = Color.WHITE;
            } else {
                pillBackground = null;
                pillText = GuiTheme.TEXT_MUTED;
            }
            rowBackground = selected ? new Color(0xDC, 0xE8, 0xE1)
                    : (row % 2 == 0 ? Color.WHITE : new Color(0xF7, 0xF5, 0xF0));
            setText(" " + s + " ");
            return this;
        }

        private Color pillBackground;
        private Color pillText;
        private Color rowBackground;

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                    java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(rowBackground);
            g2.fillRect(0, 0, getWidth(), getHeight());
            if (pillBackground != null) {
                g2.setColor(pillBackground);
                g2.fillRoundRect(6, 3, getWidth() - 13, getHeight() - 7, 12, 12);
            }
            g2.dispose();
            setForeground(pillText);
            super.paintComponent(g);
        }
    }
}
