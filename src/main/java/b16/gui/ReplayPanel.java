package b16.gui;

import b16.bench.Operation;
import b16.bench.WorkloadGenerator;
import b16.bench.WorkloadGenerator.RangeMode;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

/**
 * Workload replay: Read-Heavy vs Update-Heavy (and Mixed) on all four strategies, run in a
 * SwingWorker so the window never freezes. Shows the live cost chart and the measured table.
 */
final class ReplayPanel extends JPanel implements SalesListener {
    private static final long SEED = 20261211L;

    private final SalesDataset data;
    private final CostChartPanel chart = new CostChartPanel();
    private final ResultModel model = new ResultModel();
    private final JComboBox<RangeMode> range = new JComboBox<>(RangeMode.values());
    private final JComboBox<Integer> ops = new JComboBox<>(new Integer[] {10_000, 20_000, 100_000});
    private final JProgressBar progress = new JProgressBar(0, 100);
    private final JLabel status = new JLabel(" ");
    private final List<JButton> runButtons = new ArrayList<>();
    private final JButton cancel = new JButton("Cancel");
    private final List<WorkloadReplay.Result> results = new ArrayList<>();
    private SwingWorker<List<WorkloadReplay.Result>, Object[]> worker;

    ReplayPanel(SalesDataset data) {
        super(new BorderLayout(0, 6));
        this.data = data;
        setBackground(Theme.PANEL);
        setBorder(BorderFactory.createEmptyBorder(6, 8, 8, 8));

        JPanel row1 = row();
        row1.add(label("Replay workload:"));
        addRun(row1, "Read-Heavy", "~90% queries");
        addRun(row1, "Update-Heavy", "~89% updates");
        addRun(row1, "Mixed", "~50% queries");
        row1.add(label("  Ranges"));
        range.setSelectedItem(RangeMode.VARIED);
        row1.add(range);
        row1.add(label("Ops"));
        ops.setSelectedItem(20_000);
        ops.setRenderer(new DefaultListCellRendererGrouped());
        row1.add(ops);
        cancel.setEnabled(false);
        cancel.addActionListener(e -> {
            if (worker != null) {
                worker.cancel(true);
            }
        });
        row1.add(cancel);

        JPanel row2 = row();
        JComboBox<CostChartPanel.Metric> metric = new JComboBox<>(CostChartPanel.Metric.values());
        metric.setSelectedItem(CostChartPanel.Metric.UPDATE_P95);
        metric.addActionListener(e -> chart.setMetric((CostChartPanel.Metric) metric.getSelectedItem()));
        JCheckBox log = new JCheckBox("Log scale", true);
        log.setBackground(Theme.PANEL);
        log.addActionListener(e -> chart.setLog(log.isSelected()));
        progress.setStringPainted(true);
        progress.setPreferredSize(new Dimension(180, 20));
        status.setFont(Theme.SMALL);
        status.setForeground(Theme.MUTED);
        row2.add(label("Chart:"));
        row2.add(metric);
        row2.add(log);
        row2.add(progress);
        row2.add(status);

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setBackground(Theme.PANEL);
        top.add(row1);
        top.add(row2);

        JTable table = new JTable(model);
        table.setFont(Theme.SMALL);
        table.setRowHeight(20);
        table.getTableHeader().setFont(Theme.SMALL.deriveFont(java.awt.Font.BOLD));
        DefaultTableCellRenderer right = new DefaultTableCellRenderer();
        right.setHorizontalAlignment(SwingConstants.RIGHT);
        for (int c = 2; c < model.getColumnCount(); c++) {
            table.getColumnModel().getColumn(c).setCellRenderer(right);
        }
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(700, 130));
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));

        add(top, BorderLayout.NORTH);
        add(chart, BorderLayout.CENTER);
        add(scroll, BorderLayout.SOUTH);
    }

    private JPanel row() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 3));
        p.setBackground(Theme.PANEL);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    private JLabel label(String s) {
        JLabel l = new JLabel(s);
        l.setFont(Theme.BASE);
        return l;
    }

    private void addRun(JPanel row, String workload, String tip) {
        JButton b = new JButton(workload);
        b.setFont(Theme.BOLD);
        b.setToolTipText(tip + ", same trace for every strategy");
        b.addActionListener(e -> start(workload));
        runButtons.add(b);
        row.add(b);
    }

    @Override
    public void onSalesChanged(SalesEvent e) {
        if (e.type() == SalesEvent.Type.LOADED) {
            results.clear();
            chart.setResults(results);
            model.fireTableDataChanged();
            status.setText("Dataset: " + data.datasetName());
            progress.setValue(0);
        }
    }

    void start(String workload) {
        if (worker != null && !worker.isDone()) {
            return;
        }
        long[] initial = data.valuesCopy();
        int n = initial.length;
        int count = (Integer) ops.getSelectedItem();
        RangeMode mode = (RangeMode) range.getSelectedItem();
        List<Operation> trace;
        switch (workload) {
            case "Read-Heavy": trace = WorkloadGenerator.readHeavy(n, count, mode, SEED); break;
            case "Update-Heavy": trace = WorkloadGenerator.updateHeavy(n, count, mode, SEED); break;
            default: trace = WorkloadGenerator.mixed(n, count, mode, SEED); break;
        }
        String rangeLabel = mode.name();
        setRunning(true);
        status.setText("Replaying " + workload + " on " + Theme.money(n) + " days...");

        worker = new SwingWorker<>() {
            @Override
            protected List<WorkloadReplay.Result> doInBackground() {
                return WorkloadReplay.run(workload, rangeLabel, initial, trace,
                        (pct, stage) -> publish(new Object[] {pct, stage}), this::isCancelled);
            }

            @Override
            protected void process(List<Object[]> chunks) {
                Object[] last = chunks.get(chunks.size() - 1);
                progress.setValue((Integer) last[0]);
                status.setText(workload + "  ·  " + last[1]);
            }

            @Override
            protected void done() {
                setRunning(false);
                try {
                    List<WorkloadReplay.Result> rs = get();
                    if (rs == null) {
                        status.setText("Cancelled.");
                        return;
                    }
                    results.removeIf(r -> r.workload().equals(workload));
                    results.addAll(rs);
                    chart.setResults(results);
                    model.fireTableDataChanged();
                    progress.setValue(100);
                    boolean ok = rs.stream().allMatch(WorkloadReplay.Result::correct);
                    status.setText(workload + " done: " + Theme.money(n) + " days, " + Theme.money(count)
                            + " ops, " + rangeLabel + " ranges  ·  "
                            + (ok ? "all strategies match NaiveScan" : "MISMATCH found"));
                } catch (CancellationException ex) {
                    status.setText("Cancelled.");
                    progress.setValue(0);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(ReplayPanel.this, cause.getMessage(),
                            "Replay failed", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    private void setRunning(boolean running) {
        for (JButton b : runButtons) {
            b.setEnabled(!running);
        }
        cancel.setEnabled(running);
        range.setEnabled(!running);
        ops.setEnabled(!running);
    }

    private final class ResultModel extends AbstractTableModel {
        private final String[] cols = {"Workload", "Strategy", "Query p95", "Update p95",
                "Elems / query", "Elems / update", "Memory", "Matches NaiveScan"};

        @Override public int getRowCount() { return results.size(); }
        @Override public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int c) { return cols[c]; }

        @Override
        public Object getValueAt(int row, int col) {
            WorkloadReplay.Result r = results.get(row);
            switch (col) {
                case 0: return r.workload();
                case 1: return r.strategy().displayName();
                case 2: return Theme.nanos(r.queryP95Ns());
                case 3: return Theme.nanos(r.updateP95Ns());
                case 4: return Theme.count(r.elemsPerQuery());
                case 5: return Theme.count(r.elemsPerUpdate());
                case 6: return Theme.bytes(r.memoryBytes());
                default: return r.correct() ? "yes" : "NO";
            }
        }
    }

    private static final class DefaultListCellRendererGrouped extends javax.swing.DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index,
                                                      boolean selected, boolean focus) {
            super.getListCellRendererComponent(list, value, index, selected, focus);
            if (value instanceof Integer) {
                setText(Theme.money((Integer) value));
            }
            return this;
        }
    }
}
