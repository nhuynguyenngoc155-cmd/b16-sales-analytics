package b16.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

/**
 * The exact values that make up [L, R]. The footer adds up the rows, so the chart,
 * this table and the total card can be checked against each other (catalog p.72).
 */
final class RangeTablePanel extends JPanel implements SalesListener {
    private static final int MAX_ROWS = 200;

    private final SalesDataset data;
    private final Model model = new Model();
    private final JLabel title = new JLabel();
    private final JLabel footer = new JLabel();

    RangeTablePanel(SalesDataset data) {
        super(new BorderLayout(0, 6));
        this.data = data;
        setBackground(Theme.PANEL);
        setBorder(Theme.card());

        title.setFont(Theme.TITLE);
        title.setForeground(Theme.TEXT);
        footer.setFont(Theme.SMALL);
        footer.setForeground(Theme.MUTED);

        JTable table = new JTable(model);
        table.setFont(Theme.BASE);
        table.setRowHeight(22);
        table.getTableHeader().setFont(Theme.BOLD);
        table.setFillsViewportHeight(true);
        table.setShowVerticalLines(false);
        table.setGridColor(Theme.GRID);
        DefaultTableCellRenderer right = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus,
                                                           int row, int col) {
                super.getTableCellRendererComponent(t, v, sel, focus, row, col);
                setHorizontalAlignment(SwingConstants.RIGHT);
                setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 10));
                return this;
            }
        };
        table.getColumnModel().getColumn(0).setCellRenderer(right);
        table.getColumnModel().getColumn(1).setCellRenderer(right);
        table.getColumnModel().getColumn(0).setPreferredWidth(70);
        table.getColumnModel().getColumn(1).setPreferredWidth(170);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        add(title, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
    }

    @Override
    public void onSalesChanged(SalesEvent e) {
        if (data.size() == 0) {
            return;
        }
        int l = data.l(), r = data.r();
        int days = r - l + 1;
        int rows = Math.min(days, MAX_ROWS);
        model.reset(l, rows);
        title.setText("Values in [" + l + ", " + r + "]");
        if (rows == days) {
            long sum = 0;
            for (int d = l; d <= r; d++) {
                sum += data.value(d);
            }
            boolean same = sum == data.lastSum();
            footer.setText("<html>Sum of these " + days + " rows = <b>" + Theme.money(sum) + "</b>"
                    + (same ? " · same as total card" : " · <font color='#B91C1C'>differs from total</font>")
                    + "</html>");
        } else {
            footer.setText("First " + MAX_ROWS + " of " + Theme.money(days) + " days shown");
        }
    }

    private final class Model extends AbstractTableModel {
        private int first = 1;
        private int rows;

        void reset(int first, int rows) {
            this.first = first;
            this.rows = rows;
            fireTableDataChanged();
        }

        @Override public int getRowCount() { return rows; }
        @Override public int getColumnCount() { return 2; }
        @Override public String getColumnName(int c) { return c == 0 ? "Day" : "Sales (VND)"; }

        @Override
        public Object getValueAt(int row, int col) {
            int day = first + row;
            return col == 0 ? String.valueOf(day) : Theme.money(data.value(day));
        }
    }
}
