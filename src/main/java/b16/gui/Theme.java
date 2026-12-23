package b16.gui;

import b16.engine.IndexFactory;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.text.NumberFormat;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.border.Border;

/** Shared colors, fonts and number formats for all views. */
final class Theme {
    private Theme() { }

    static final Color WINDOW = new Color(0xF3F4F6);
    static final Color PANEL = Color.WHITE;
    static final Color LINE = new Color(0xE2E5EA);
    static final Color GRID = new Color(0xEEF0F3);
    static final Color TEXT = new Color(0x1F2933);
    static final Color MUTED = new Color(0x6B7280);
    static final Color SERIES = new Color(0x3B6FD8);
    static final Color SERIES_SOFT = new Color(0xA9C1F0);
    static final Color RANGE = new Color(0xE8890C);
    static final Color RANGE_BAND = new Color(232, 137, 12, 38);
    static final Color GOOD = new Color(0x15803D);
    static final Color GOOD_BG = new Color(0xDCFCE7);
    static final Color BAD = new Color(0xB91C1C);
    static final Color BAD_BG = new Color(0xFEE2E2);
    static final Color TRACE = new Color(0xEA580C);
    static final Color TRACE_BG = new Color(0xFFEDD5);
    static final Color CELL = new Color(0xF8FAFC);
    static final Color CELL_EMPTY = new Color(0xF1F3F5);

    static final String FAMILY = "Segoe UI";
    static final Font BASE = new Font(FAMILY, Font.PLAIN, 13);
    static final Font SMALL = new Font(FAMILY, Font.PLAIN, 11);
    static final Font BOLD = new Font(FAMILY, Font.BOLD, 13);
    static final Font TITLE = new Font(FAMILY, Font.BOLD, 14);
    static final Font BIG = new Font(FAMILY, Font.BOLD, 26);

    private static final NumberFormat GROUPED = NumberFormat.getIntegerInstance(Locale.US);

    static Color strategyColor(IndexFactory.Type t) {
        switch (t) {
            case NAIVE: return new Color(0x8B95A5);
            case PREFIX: return new Color(0xE8890C);
            case FENWICK: return new Color(0x3B6FD8);
            case SQRT: return new Color(0x8E5BD0);
            case LAZY_PREFIX: return new Color(0xD9568A);
            default: return new Color(0x0F9D76);
        }
    }

    static String money(long v) {
        return GROUPED.format(v);
    }

    static String count(double v) {
        if (v >= 100) {
            return GROUPED.format(Math.round(v));
        }
        return String.format(Locale.US, "%.1f", v);
    }

    static String compact(double v) {
        double a = Math.abs(v);
        if (a >= 1e12) return trim(v / 1e12) + "T";
        if (a >= 1e9) return trim(v / 1e9) + "B";
        if (a >= 1e6) return trim(v / 1e6) + "M";
        if (a >= 1e3) return trim(v / 1e3) + "K";
        return trim(v);
    }

    private static String trim(double v) {
        String s = String.format(Locale.US, "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    static String nanos(double ns) {
        if (ns >= 1e6) return scaled(ns / 1e6) + " ms";
        if (ns >= 1e3) return scaled(ns / 1e3) + " µs";
        return String.format(Locale.US, "%.0f ns", ns);
    }

    private static String scaled(double v) {
        String f = v >= 100 ? "%.0f" : v >= 10 ? "%.1f" : "%.2f";
        return String.format(Locale.US, f, v);
    }

    static String bytes(long b) {
        if (b >= 1 << 20) return String.format(Locale.US, "%.2f MB", b / (double) (1 << 20));
        if (b >= 1 << 10) return String.format(Locale.US, "%.1f KB", b / 1024.0);
        return b + " B";
    }

    static Border card() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE),
                BorderFactory.createEmptyBorder(10, 12, 10, 12));
    }

    static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g2;
    }

    static void style(JComponent c) {
        c.setFont(BASE);
        c.setForeground(TEXT);
    }
}
