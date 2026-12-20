package b16.gui;

import java.awt.BasicStroke;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BiConsumer;
import javax.swing.JPanel;

/**
 * Time-series chart of daily sales with the active [L, R] shaded (Observer: redraws on every event).
 * Up to 150 days it draws one bar per day; above that it draws the min..max of the days under each
 * pixel column, so 100,000 days stay smooth while every value is still read.
 * Drag across the chart to pick a new [L, R].
 */
final class SalesChartPanel extends JPanel implements SalesListener {
    private static final int LEFT = 64, RIGHT = 18, TOP = 40, BOTTOM = 34;
    private static final int BAR_LIMIT = 150;

    private final SalesDataset data;
    private final BiConsumer<Integer, Integer> onRangePicked;
    private int dragFrom = -1;
    private int dragTo = -1;

    SalesChartPanel(SalesDataset data, BiConsumer<Integer, Integer> onRangePicked) {
        this.data = data;
        this.onRangePicked = onRangePicked;
        setBackground(Theme.PANEL);
        setPreferredSize(new Dimension(760, 300));
        setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
        setToolTipText("");
        MouseAdapter mouse = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                dragFrom = dayAt(e.getX());
                dragTo = dragFrom;
                repaint();
            }
            @Override public void mouseDragged(MouseEvent e) {
                if (dragFrom > 0) {
                    dragTo = dayAt(e.getX());
                    repaint();
                }
            }
            @Override public void mouseReleased(MouseEvent e) {
                if (dragFrom > 0) {
                    int a = Math.min(dragFrom, dragTo);
                    int b = Math.max(dragFrom, dragTo);
                    dragFrom = -1;
                    dragTo = -1;
                    repaint();
                    onRangePicked.accept(a, b);
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    @Override
    public void onSalesChanged(SalesEvent e) {
        repaint();
    }

    private int plotW() { return Math.max(1, getWidth() - LEFT - RIGHT); }
    private int plotH() { return Math.max(1, getHeight() - TOP - BOTTOM); }

    private int dayAt(int x) {
        int n = data.size();
        int d = (int) Math.floor((x - LEFT) / (double) plotW() * n) + 1;
        return Math.max(1, Math.min(n, d));
    }

    private double xOf(double day) {
        return LEFT + (day - 1) / data.size() * plotW();
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        if (data.size() == 0 || e.getX() < LEFT || e.getX() > LEFT + plotW()) {
            return null;
        }
        int d = dayAt(e.getX());
        return "Day " + d + ": " + Theme.money(data.value(d)) + " VND";
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int n = data.size();
        if (n == 0) {
            return;
        }
        Graphics2D g2 = Theme.smooth(g);
        int w = plotW(), h = plotH();
        int bottom = TOP + h;

        long max = 1;
        for (int d = 1; d <= n; d++) {
            max = Math.max(max, data.value(d));
        }
        double top = niceCeil(max);

        g2.setFont(Theme.TITLE);
        g2.setColor(Theme.TEXT);
        g2.drawString("Daily sales (VND)", LEFT, 20);
        g2.setFont(Theme.SMALL);
        g2.setColor(Theme.MUTED);
        String sub = Theme.money(n) + " days  ·  " + data.strategy().displayName()
                + "  ·  range [" + data.l() + ", " + data.r() + "] shaded  ·  drag on the chart to choose [L, R]";
        g2.drawString(sub, LEFT + 140, 20);

        FontMetrics fm = g2.getFontMetrics();
        for (int i = 0; i <= 4; i++) {
            double v = top * i / 4;
            int y = (int) Math.round(bottom - v / top * h);
            g2.setColor(Theme.GRID);
            g2.drawLine(LEFT, y, LEFT + w, y);
            g2.setColor(Theme.MUTED);
            String s = Theme.compact(v);
            g2.drawString(s, LEFT - 8 - fm.stringWidth(s), y + 4);
        }

        int l = data.l(), r = data.r();
        if (dragFrom > 0) {
            l = Math.min(dragFrom, dragTo);
            r = Math.max(dragFrom, dragTo);
        }
        int bx0 = (int) Math.floor(xOf(l));
        int bx1 = (int) Math.ceil(xOf(r + 1));
        g2.setColor(Theme.RANGE_BAND);
        g2.fillRect(bx0, TOP, Math.max(2, bx1 - bx0), h);
        g2.setColor(Theme.RANGE);
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawLine(bx0, TOP, bx0, bottom);
        g2.drawLine(bx1, TOP, bx1, bottom);

        if (n <= BAR_LIMIT) {
            drawBars(g2, n, top, l, r);
        } else {
            drawEnvelope(g2, n, top, l, r);
        }

        int edited = data.lastEditDay();
        if (edited >= 1 && edited <= n) {
            int ex = (int) Math.round(xOf(edited + 0.5));
            int my = n <= 31 ? bottom + 16 : bottom + 2;
            g2.setColor(Theme.BAD);
            g2.fillPolygon(new int[] {ex - 5, ex + 5, ex}, new int[] {my + 7, my + 7, my}, 3);
        }

        g2.setColor(Theme.LINE);
        g2.drawLine(LEFT, bottom, LEFT + w, bottom);
        g2.setColor(Theme.MUTED);
        g2.setFont(Theme.SMALL);
        if (n > 31) {
            drawDayLabel(g2, 1, bottom);
            drawDayLabel(g2, n, bottom);
            drawDayLabel(g2, (n + 1) / 2, bottom);
        } else {
            g2.dispose();
            return;
        }
        String band = "[" + l + ", " + r + "]";
        g2.setColor(Theme.RANGE);
        g2.setFont(Theme.BOLD);
        int bw = g2.getFontMetrics().stringWidth(band);
        int lx = Math.max(LEFT, Math.min(LEFT + w - bw, (bx0 + bx1) / 2 - bw / 2));
        g2.drawString(band, lx, TOP - 6);
        g2.dispose();
    }

    private void drawDayLabel(Graphics2D g2, int day, int bottom) {
        String s = "day " + Theme.money(day);
        int x = (int) Math.round(xOf(day + 0.5)) - g2.getFontMetrics().stringWidth(s) / 2;
        x = Math.max(LEFT - 10, Math.min(getWidth() - RIGHT - g2.getFontMetrics().stringWidth(s), x));
        g2.drawString(s, x, bottom + 24);
    }

    private void drawBars(Graphics2D g2, int n, double top, int l, int r) {
        int h = plotH(), bottom = TOP + h;
        double slot = plotW() / (double) n;
        double gap = Math.min(10, slot * 0.25);
        for (int d = 1; d <= n; d++) {
            long v = data.value(d);
            int y = (int) Math.round(bottom - v / top * h);
            int x = (int) Math.round(xOf(d) + gap / 2);
            int bw = Math.max(1, (int) Math.round(slot - gap));
            boolean in = d >= l && d <= r;
            g2.setColor(in ? Theme.RANGE : Theme.SERIES_SOFT);
            g2.fillRoundRect(x, y, bw, bottom - y, Math.min(6, bw), Math.min(6, bw));
            if (n <= 31) {
                g2.setFont(Theme.BOLD);
                String s = Theme.compact(v);
                int sw = g2.getFontMetrics().stringWidth(s);
                if (sw < slot) {
                    g2.setColor(Theme.TEXT);
                    g2.drawString(s, x + bw / 2 - sw / 2, y - 5);
                }
                g2.setFont(Theme.SMALL);
                g2.setColor(Theme.MUTED);
                String ds = String.valueOf(d);
                g2.drawString(ds, x + bw / 2 - g2.getFontMetrics().stringWidth(ds) / 2, bottom + 13);
            }
        }
    }

    private void drawEnvelope(Graphics2D g2, int n, double top, int l, int r) {
        int w = plotW(), h = plotH(), bottom = TOP + h;
        int[] avgY = new int[w];
        boolean[] inRange = new boolean[w];
        for (int px = 0; px < w; px++) {
            int from = (int) ((long) px * n / w) + 1;
            int to = (int) ((long) (px + 1) * n / w);
            if (to < from) {
                to = from;
            }
            long lo = Long.MAX_VALUE, hi = Long.MIN_VALUE, sum = 0;
            for (int d = from; d <= to; d++) {
                long v = data.value(d);
                lo = Math.min(lo, v);
                hi = Math.max(hi, v);
                sum += v;
            }
            inRange[px] = to >= l && from <= r;
            int y1 = (int) Math.round(bottom - hi / top * h);
            int y0 = (int) Math.round(bottom - lo / top * h);
            avgY[px] = (int) Math.round(bottom - (sum / (double) (to - from + 1)) / top * h);
            g2.setColor(inRange[px] ? new java.awt.Color(0xF5C48A) : Theme.SERIES_SOFT);
            g2.drawLine(LEFT + px, y1, LEFT + px, Math.max(y1 + 1, y0));
        }
        g2.setStroke(new BasicStroke(1.4f));
        for (int px = 1; px < w; px++) {
            g2.setColor(inRange[px] ? Theme.RANGE : Theme.SERIES);
            g2.drawLine(LEFT + px - 1, avgY[px - 1], LEFT + px, avgY[px]);
        }
    }

    private static double niceCeil(double v) {
        double p = Math.pow(10, Math.floor(Math.log10(v)));
        for (double m : new double[] {1, 2, 2.5, 5, 10}) {
            if (m * p >= v) {
                return m * p;
            }
        }
        return 10 * p;
    }
}
