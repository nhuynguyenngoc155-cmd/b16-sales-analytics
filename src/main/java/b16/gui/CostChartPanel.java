package b16.gui;

import b16.engine.IndexFactory;

import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;
import javax.swing.JPanel;

/** Grouped bar chart: one group per replayed workload, one bar per strategy, for the chosen metric. */
final class CostChartPanel extends JPanel {

    enum Metric {
        QUERY_P95("p95 query latency", true, WorkloadReplay.Result::queryP95Ns),
        UPDATE_P95("p95 update latency", true, WorkloadReplay.Result::updateP95Ns),
        ELEMS_QUERY("Elements touched per query", false, WorkloadReplay.Result::elemsPerQuery),
        ELEMS_UPDATE("Elements touched per update", false, WorkloadReplay.Result::elemsPerUpdate),
        MEMORY("Index memory", false, r -> r.memoryBytes());

        final String label;
        final boolean time;
        final ToDoubleFunction<WorkloadReplay.Result> value;

        Metric(String label, boolean time, ToDoubleFunction<WorkloadReplay.Result> value) {
            this.label = label;
            this.time = time;
            this.value = value;
        }

        String format(double v) {
            if (this == MEMORY) return Theme.bytes((long) v);
            return time ? Theme.nanos(v) : Theme.count(v);
        }

        @Override public String toString() { return label; }
    }

    private static final String[] ORDER = {"Read-Heavy", "Update-Heavy", "Mixed"};
    private static final int LEFT = 70, RIGHT = 16, TOP = 46, BOTTOM = 40;

    private final List<WorkloadReplay.Result> results = new ArrayList<>();
    private Metric metric = Metric.UPDATE_P95;
    private boolean log = true;

    CostChartPanel() {
        setBackground(Theme.PANEL);
        setPreferredSize(new Dimension(700, 250));
    }

    void setResults(List<WorkloadReplay.Result> rs) {
        results.clear();
        results.addAll(rs);
        repaint();
    }

    void setMetric(Metric m) { metric = m; repaint(); }

    void setLog(boolean on) { log = on; repaint(); }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = Theme.smooth(g);
        g2.setFont(Theme.TITLE);
        g2.setColor(Theme.TEXT);
        g2.drawString(metric.label + (log ? "  (log scale)" : ""), LEFT, 22);

        List<String> groups = new ArrayList<>();
        for (String w : ORDER) {
            for (WorkloadReplay.Result r : results) {
                if (r.workload().equals(w) && !groups.contains(w)) {
                    groups.add(w);
                }
            }
        }
        if (groups.isEmpty()) {
            g2.setFont(Theme.BASE);
            g2.setColor(Theme.MUTED);
            g2.drawString("Press Read-Heavy or Update-Heavy to replay a workload on all four strategies.",
                    LEFT, TOP + 30);
            g2.dispose();
            return;
        }

        double max = 0, minPos = Double.MAX_VALUE;
        for (WorkloadReplay.Result r : results) {
            double v = metric.value.applyAsDouble(r);
            max = Math.max(max, v);
            if (v > 0) {
                minPos = Math.min(minPos, v);
            }
        }
        if (max <= 0) {
            max = 1;
            minPos = 1;
        }
        double lo = log ? Math.pow(10, Math.floor(Math.log10(minPos))) : 0;
        double hi = log ? Math.pow(10, Math.ceil(Math.log10(max) + 1e-9)) : max * 1.15;
        if (log && hi <= lo) {
            hi = lo * 10;
        }

        int w = getWidth() - LEFT - RIGHT, h = getHeight() - TOP - BOTTOM, bottom = TOP + h;
        g2.setFont(Theme.SMALL);
        FontMetrics fm = g2.getFontMetrics();
        if (log) {
            for (double t = lo; t <= hi * 1.0001; t *= 10) {
                int y = yOf(t, lo, hi, h, bottom);
                g2.setColor(Theme.GRID);
                g2.drawLine(LEFT, y, LEFT + w, y);
                g2.setColor(Theme.MUTED);
                String s = metric.format(t);
                g2.drawString(s, LEFT - 6 - fm.stringWidth(s), y + 4);
            }
        } else {
            for (int i = 0; i <= 4; i++) {
                double t = hi * i / 4;
                int y = yOf(t, lo, hi, h, bottom);
                g2.setColor(Theme.GRID);
                g2.drawLine(LEFT, y, LEFT + w, y);
                g2.setColor(Theme.MUTED);
                String s = metric.format(t);
                g2.drawString(s, LEFT - 6 - fm.stringWidth(s), y + 4);
            }
        }

        IndexFactory.Type[] types = IndexFactory.Type.values();
        int groupW = w / groups.size();
        int barW = Math.max(8, Math.min(56, (groupW - 40) / types.length));
        for (int gi = 0; gi < groups.size(); gi++) {
            String wl = groups.get(gi);
            int gx = LEFT + gi * groupW + (groupW - barW * types.length) / 2;
            for (int ti = 0; ti < types.length; ti++) {
                WorkloadReplay.Result r = find(wl, types[ti]);
                if (r == null) {
                    continue;
                }
                double v = metric.value.applyAsDouble(r);
                int y = yOf(Math.max(v, lo), lo, hi, h, bottom);
                int x = gx + ti * barW;
                g2.setColor(Theme.strategyColor(types[ti]));
                g2.fillRect(x + 3, y, barW - 6, bottom - y);
                String s = metric.format(v) + (r.correct() ? "" : " !");
                g2.setFont(Theme.SMALL);
                int sw = g2.getFontMetrics().stringWidth(s);
                g2.setColor(r.correct() ? Theme.TEXT : Theme.BAD);
                if (sw <= barW + 4) {
                    g2.drawString(s, x + barW / 2 - sw / 2, y - 4);
                } else {
                    Graphics2D r2 = (Graphics2D) g2.create();
                    r2.rotate(-Math.PI / 2, x + barW / 2 + 4, y - 4);
                    r2.drawString(s, x + barW / 2 + 4, y - 4);
                    r2.dispose();
                }
            }
            g2.setFont(Theme.BOLD);
            g2.setColor(Theme.TEXT);
            int lw = g2.getFontMetrics().stringWidth(wl);
            g2.drawString(wl, LEFT + gi * groupW + groupW / 2 - lw / 2, bottom + 20);
        }
        g2.setColor(Theme.LINE);
        g2.drawLine(LEFT, bottom, LEFT + w, bottom);

        g2.setFont(Theme.SMALL);
        int lx = getWidth() - RIGHT;
        for (int ti = types.length - 1; ti >= 0; ti--) {
            String s = types[ti].displayName();
            int sw = g2.getFontMetrics().stringWidth(s);
            lx -= sw + 22;
            g2.setColor(Theme.strategyColor(types[ti]));
            g2.fillRect(lx, 12, 12, 12);
            g2.setColor(Theme.TEXT);
            g2.drawString(s, lx + 16, 22);
        }
        g2.dispose();
    }

    private WorkloadReplay.Result find(String workload, IndexFactory.Type t) {
        for (WorkloadReplay.Result r : results) {
            if (r.workload().equals(workload) && r.strategy() == t) {
                return r;
            }
        }
        return null;
    }

    private int yOf(double v, double lo, double hi, int h, int bottom) {
        double f = log ? (Math.log10(v) - Math.log10(lo)) / (Math.log10(hi) - Math.log10(lo))
                : (v - lo) / (hi - lo);
        return (int) Math.round(bottom - Math.max(0, Math.min(1, f)) * h);
    }
}
