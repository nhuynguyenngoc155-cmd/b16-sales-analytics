package b16.gui;

import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.JPanel;

/** Total Revenue card: range total, days covered and the live Verified badge (Observer view). */
final class TotalCardPanel extends JPanel implements SalesListener {
    private final SalesDataset data;

    TotalCardPanel(SalesDataset data) {
        this.data = data;
        setBackground(Theme.PANEL);
        setBorder(Theme.card());
        setPreferredSize(new Dimension(320, 196));
    }

    @Override
    public void onSalesChanged(SalesEvent e) {
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (data.size() == 0 || data.lastQuery() == null) {
            return;
        }
        Graphics2D g2 = Theme.smooth(g);
        int x = 14;
        int l = data.l(), r = data.r();

        g2.setFont(Theme.SMALL);
        g2.setColor(Theme.MUTED);
        g2.drawString("TOTAL REVENUE  ·  days " + Theme.money(l) + " to " + Theme.money(r), x, 26);

        g2.setFont(Theme.BIG);
        g2.setColor(Theme.TEXT);
        String total = Theme.money(data.lastSum());
        FontMetrics fm = g2.getFontMetrics();
        if (fm.stringWidth(total + " VND") > getWidth() - 2 * x) {
            g2.setFont(Theme.BIG.deriveFont(20f));
        }
        g2.drawString(total, x, 62);
        int tw = g2.getFontMetrics().stringWidth(total);
        g2.setFont(Theme.BASE);
        g2.setColor(Theme.MUTED);
        g2.drawString("VND", x + tw + 6, 62);

        g2.setFont(Theme.BOLD);
        g2.setColor(Theme.TEXT);
        int days = r - l + 1;
        g2.drawString(Theme.money(days) + (days == 1 ? " day covered" : " days covered")
                + "   (R - L + 1)", x, 90);

        boolean ok = data.lastVerified();
        String badge = ok ? "VERIFIED  ·  matches NaiveScan reference" : "MISMATCH  ·  differs from NaiveScan";
        g2.setFont(Theme.BOLD);
        int bw = g2.getFontMetrics().stringWidth(badge) + 34;
        g2.setColor(ok ? Theme.GOOD_BG : Theme.BAD_BG);
        g2.fillRoundRect(x, 104, bw, 28, 28, 28);
        g2.setColor(ok ? Theme.GOOD : Theme.BAD);
        g2.fillOval(x + 10, 113, 10, 10);
        g2.drawString(badge, x + 26, 123);

        StatsSnapshot q = data.lastQuery();
        g2.setFont(Theme.SMALL);
        g2.setColor(Theme.MUTED);
        g2.drawString(data.strategy().displayName() + "  ·  " + Theme.money(q.touched())
                + " elements touched  ·  " + Theme.nanos(q.latencyNanos()), x, 156);
        g2.drawString("Index memory " + Theme.bytes(q.memoryBytes()) + "  ·  capacity "
                + Theme.money(data.capacity()) + " slots", x, 174);
        g2.dispose();
    }
}
