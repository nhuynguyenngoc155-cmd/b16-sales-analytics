package b16.gui;

import b16.engine.IndexFactory;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.util.HashMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * Update trace: which array cells or tree nodes the last edit and the last query touched,
 * taken from OpStats.trace. With "Animate" on, the cells light up one by one in the order
 * the engine touched them. Small datasets (capacity <= 32) draw the whole structure.
 */
final class TracePanel extends JPanel implements SalesListener {
    private final SalesDataset data;
    private final View editView = new View("LAST EDIT");
    private final View queryView = new View("LAST QUERY");
    private final JCheckBox animate = new JCheckBox("Animate", true);
    private final Timer timer;

    TracePanel(SalesDataset data) {
        super(new BorderLayout());
        this.data = data;
        setBackground(Theme.PANEL);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        bar.setBackground(Theme.PANEL);
        JLabel hint = new JLabel("Orange = touched by the engine, numbered in the order it was touched.");
        hint.setFont(Theme.SMALL);
        hint.setForeground(Theme.MUTED);
        animate.setFont(Theme.BASE);
        animate.setBackground(Theme.PANEL);
        JButton replay = new JButton("Replay animation");
        replay.setFont(Theme.BASE);
        replay.addActionListener(e -> {
            editView.restart(true);
            queryView.restart(true);
            startTimer();
        });
        bar.add(animate);
        bar.add(replay);
        bar.add(hint);

        JPanel views = new JPanel(new GridLayout(2, 1, 0, 8));
        views.setBackground(Theme.PANEL);
        views.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 8));
        views.add(editView);
        views.add(queryView);
        add(bar, BorderLayout.NORTH);
        add(views, BorderLayout.CENTER);

        timer = new Timer(260, e -> {
            boolean more = editView.step() | queryView.step();
            if (!more) {
                ((Timer) e.getSource()).stop();
            }
        });
    }

    private void startTimer() {
        if (!timer.isRunning()) {
            timer.start();
        }
    }

    @Override
    public void onSalesChanged(SalesEvent e) {
        boolean anim = animate.isSelected();
        if (e.type() == SalesEvent.Type.QUERIED) {
            queryView.show(data.lastQuery(), "rangeSum(" + data.l() + ", " + data.r() + ") = "
                    + Theme.money(data.lastSum()), anim);
        } else {
            editView.show(data.lastEdit(), data.lastEditText(), anim);
        }
        if (anim) {
            startTimer();
        }
    }

    private final class View extends JPanel {
        private final String label;
        private StatsSnapshot snap;
        private String text = "";
        private int reveal;

        View(String label) {
            this.label = label;
            setBackground(Theme.CELL);
            setBorder(BorderFactory.createLineBorder(Theme.LINE));
        }

        void show(StatsSnapshot s, String t, boolean anim) {
            if (s == null || s == snap) {
                return;
            }
            snap = s;
            text = t;
            restart(anim);
        }

        void restart(boolean anim) {
            reveal = (anim && snap != null) ? 0 : (snap == null ? 0 : snap.trace().length);
            repaint();
        }

        boolean step() {
            if (snap != null && reveal < snap.trace().length) {
                reveal++;
                repaint();
                return true;
            }
            return false;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (snap == null || data.size() == 0) {
                return;
            }
            Graphics2D g2 = Theme.smooth(g);
            IndexFactory.Type type = data.strategy();
            int cap = data.capacity();

            g2.setFont(Theme.BOLD);
            g2.setColor(Theme.TRACE);
            g2.drawString(label, 12, 20);
            int lx = 12 + g2.getFontMetrics().stringWidth(label) + 10;
            g2.setColor(Theme.TEXT);
            g2.drawString(text, lx, 20);
            g2.setFont(Theme.SMALL);
            g2.setColor(Theme.MUTED);
            String stats = type.displayName() + "  ·  " + Theme.money(snap.touched()) + " elements touched  ·  "
                    + Theme.nanos(snap.latencyNanos()) + "  ·  " + structureName(type, cap);
            g2.drawString(stats, 12, 37);

            int[] trace = snap.trace();
            if (trace.length == 0) {
                g2.drawString("No per-cell trace for this operation.", 12, 60);
                g2.dispose();
                return;
            }
            Map<Integer, Integer> lastStep = new HashMap<>();
            for (int i = 0; i < reveal; i++) {
                lastStep.put(trace[i], i + 1);
            }
            int current = reveal > 0 && reveal <= trace.length ? trace[reveal - 1] : Integer.MIN_VALUE;
            boolean animating = reveal < trace.length;

            int top = 48, bottom = getHeight() - 26;
            if (cap <= 32) {
                if (type == IndexFactory.Type.SEGMENT) {
                    drawTree(g2, cap, top, bottom, lastStep, animating ? current : Integer.MIN_VALUE);
                } else {
                    drawCells(g2, type, cap, top, lastStep, animating ? current : Integer.MIN_VALUE);
                }
            } else {
                drawChips(g2, trace, top, bottom);
            }
            drawSequence(g2, trace, getHeight() - 9);
            g2.dispose();
        }

        private String structureName(IndexFactory.Type type, int cap) {
            switch (type) {
                case NAIVE: return "array a[1.." + cap + "]";
                case PREFIX: return "prefix array P[0.." + cap + "], P[i] = sum of days 1..i";
                case FENWICK: return "tree[1.." + cap + "], cell i = sum of days (i - lowbit(i), i]";
                case SQRT: return "values a[1.." + cap + "] + one sum cell per block (ids after " + cap + ")";
                case LAZY_PREFIX: return "values a[1.." + cap + "] + prefix P[0.." + cap + "], rebuilt lazily";
                default: return "segment tree nodes (heap id, root = 1)";
            }
        }

        private void drawCells(Graphics2D g2, IndexFactory.Type type, int cap, int top,
                               Map<Integer, Integer> steps, int current) {
            int first = (type == IndexFactory.Type.PREFIX || type == IndexFactory.Type.LAZY_PREFIX) ? 0 : 1;
            int count = cap - first + 1;
            int avail = getWidth() - 24;
            int cw = Math.max(26, Math.min(58, avail / count));
            int ch = 40;
            int x0 = 12, y = top + 8;
            for (int i = first; i <= cap; i++) {
                int x = x0 + (i - first) * cw;
                boolean active = i <= data.size();
                Integer step = steps.get(i);
                drawBox(g2, x, y, cw - 4, ch, step, i == current, active);
                g2.setFont(Theme.BOLD);
                g2.setColor(i == current ? Color.WHITE : Theme.TEXT);
                String s = String.valueOf(i);
                g2.drawString(s, x + (cw - 4) / 2 - g2.getFontMetrics().stringWidth(s) / 2, y + 17);
                if (type == IndexFactory.Type.FENWICK) {
                    int lo = i - (i & -i) + 1;
                    String range = lo == i ? "d" + i : lo + "-" + i;
                    g2.setFont(Theme.SMALL);
                    g2.setColor(i == current ? Color.WHITE : Theme.MUTED);
                    g2.drawString(range, x + (cw - 4) / 2 - g2.getFontMetrics().stringWidth(range) / 2, y + 33);
                }
            }
            g2.setFont(Theme.SMALL);
            g2.setColor(Theme.MUTED);
            g2.drawString("Grey cells are beyond the last day (free slots kept for append).", 12, y + ch + 18);
        }

        private void drawTree(Graphics2D g2, int cap, int top, int bottom,
                              Map<Integer, Integer> steps, int current) {
            int leaves = 1;
            while (leaves < cap) {
                leaves <<= 1;
            }
            int levels = Integer.numberOfTrailingZeros(leaves) + 1;
            int levelH = Math.max(18, Math.min(40, (bottom - top - 6) / levels));
            int boxH = Math.min(24, levelH - 6);
            int w = getWidth() - 24;
            g2.setStroke(new BasicStroke(1f));
            for (int p = 2; p < 2 * leaves; p++) {
                int[] c = center(p, leaves, w, top, levelH);
                int[] pc = center(p / 2, leaves, w, top, levelH);
                g2.setColor(Theme.LINE);
                g2.drawLine(c[0], c[1], pc[0], pc[1] + boxH / 2);
            }
            for (int p = 1; p < 2 * leaves; p++) {
                int depth = 31 - Integer.numberOfLeadingZeros(p);
                int span = leaves >> depth;
                int lo = (p - (1 << depth)) * span + 1;
                int hi = lo + span - 1;
                int slot = w >> depth;
                int bw = Math.max(16, Math.min(60, slot - 4));
                int[] c = center(p, leaves, w, top, levelH);
                boolean active = lo <= data.size();
                drawBox(g2, c[0] - bw / 2, c[1] - boxH / 2, bw, boxH, steps.get(p), p == current, active);
                String s = lo == hi ? String.valueOf(lo) : lo + "-" + hi;
                g2.setFont(Theme.SMALL);
                if (g2.getFontMetrics().stringWidth(s) > bw - 2) {
                    s = String.valueOf(lo);
                }
                g2.setColor(p == current ? Color.WHITE : Theme.TEXT);
                g2.drawString(s, c[0] - g2.getFontMetrics().stringWidth(s) / 2, c[1] + 4);
            }
        }

        private int[] center(int p, int leaves, int w, int top, int levelH) {
            int depth = 31 - Integer.numberOfLeadingZeros(p);
            int k = p - (1 << depth);
            double slot = w / (double) (1 << depth);
            return new int[] {12 + (int) Math.round((k + 0.5) * slot), top + 12 + depth * levelH};
        }

        private void drawBox(Graphics2D g2, int x, int y, int w, int h, Integer step, boolean current,
                             boolean active) {
            Color fill = current ? Theme.TRACE : step != null ? Theme.TRACE_BG : active ? Color.WHITE : Theme.CELL_EMPTY;
            g2.setColor(fill);
            g2.fillRoundRect(x, y, w, h, 8, 8);
            g2.setStroke(new BasicStroke(step != null || current ? 2f : 1f));
            g2.setColor(step != null || current ? Theme.TRACE : Theme.LINE);
            g2.drawRoundRect(x, y, w, h, 8, 8);
            if (step != null && !current) {
                g2.setFont(Theme.SMALL.deriveFont(java.awt.Font.BOLD, 10f));
                String s = String.valueOf(step);
                int sw = g2.getFontMetrics().stringWidth(s) + 6;
                g2.setColor(Theme.TRACE);
                g2.fillRoundRect(x + w - sw + 3, y - 7, sw, 13, 13, 13);
                g2.setColor(Color.WHITE);
                g2.drawString(s, x + w - sw + 6, y + 3);
            }
        }

        private void drawChips(Graphics2D g2, int[] trace, int top, int bottom) {
            g2.setFont(Theme.SMALL);
            FontMetrics fm = g2.getFontMetrics();
            int x = 12, y = top + 6, h = 20;
            for (int i = 0; i < trace.length; i++) {
                String s = "#" + Theme.money(trace[i]);
                int w = fm.stringWidth(s) + 14;
                if (x + w > getWidth() - 12) {
                    x = 12;
                    y += h + 6;
                }
                if (y + h > bottom) {
                    break;
                }
                boolean on = i < reveal;
                boolean cur = i == reveal - 1 && reveal < trace.length;
                g2.setColor(cur ? Theme.TRACE : on ? Theme.TRACE_BG : Color.WHITE);
                g2.fillRoundRect(x, y, w, h, h, h);
                g2.setColor(on || cur ? Theme.TRACE : Theme.LINE);
                g2.drawRoundRect(x, y, w, h, h, h);
                g2.setColor(cur ? Color.WHITE : Theme.TEXT);
                g2.drawString(s, x + 7, y + 14);
                x += w + 6;
            }
            if (snap.traceTruncated()) {
                g2.setColor(Theme.MUTED);
                g2.drawString("... trace keeps the first " + trace.length + " of "
                        + Theme.money(snap.touched()) + " touched elements", x, y + 14);
            }
        }

        private void drawSequence(Graphics2D g2, int[] trace, int y) {
            if (data.capacity() > 32) {
                return;
            }
            StringBuilder done = new StringBuilder("Order: ");
            for (int i = 0; i < trace.length; i++) {
                if (i > 0) {
                    done.append(" -> ");
                }
                done.append(i < reveal ? String.valueOf(trace[i]) : "?");
            }
            g2.setFont(Theme.SMALL);
            g2.setColor(Theme.MUTED);
            g2.drawString(done.toString(), 12, y);
        }
    }
}
