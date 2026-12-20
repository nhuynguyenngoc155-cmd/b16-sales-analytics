package b16.gui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * B16 dashboard window. SalesDataset is the subject; the control bar, chart, total card,
 * range table, trace view and replay panel all register as SalesListener observers.
 */
public final class Dashboard extends JFrame {
    private final SalesDataset data = new SalesDataset();
    private final ControlBar controls = new ControlBar(data);

    public Dashboard() {
        super("B16 - Live Sales Analytics with Dynamic Range Queries");
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        SalesChartPanel chart = new SalesChartPanel(data, this::pickRange);
        TotalCardPanel total = new TotalCardPanel(data);
        RangeTablePanel table = new RangeTablePanel(data);
        TracePanel trace = new TracePanel(data);
        ReplayPanel replay = new ReplayPanel(data);

        data.addListener(controls);
        data.addListener(chart);
        data.addListener(total);
        data.addListener(table);
        data.addListener(trace);
        data.addListener(replay);

        JPanel chartCard = new JPanel(new BorderLayout());
        chartCard.setBackground(Theme.PANEL);
        chartCard.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        chartCard.add(chart);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.BOLD);
        tabs.addTab("Operation trace", trace);
        tabs.addTab("Cost comparison (workload replay)", replay);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, chartCard, tabs);
        split.setResizeWeight(0.42);
        split.setBorder(null);
        split.setDividerSize(6);

        JPanel side = new JPanel(new BorderLayout(0, 8));
        side.setBackground(Theme.WINDOW);
        side.setPreferredSize(new Dimension(360, 600));
        side.add(total, BorderLayout.NORTH);
        side.add(table, BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(8, 0));
        center.setBackground(Theme.WINDOW);
        center.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        center.add(split, BorderLayout.CENTER);
        center.add(side, BorderLayout.EAST);

        getContentPane().setBackground(Theme.WINDOW);
        add(controls, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);

        bindKey(KeyStroke.getKeyStroke(KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK), "undo", data::undo);
        bindKey(KeyStroke.getKeyStroke(KeyEvent.VK_Y, InputEvent.CTRL_DOWN_MASK), "redo", data::redo);

        controls.loadSelected();
        setMinimumSize(new Dimension(1100, 720));
        setSize(1360, 860);
        setLocationRelativeTo(null);
    }

    private void pickRange(int l, int r) {
        try {
            data.query(l, r);
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid range", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void bindKey(KeyStroke key, String name, Runnable action) {
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(key, name);
        getRootPane().getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                try {
                    action.run();
                } catch (IllegalStateException ex) {
                    getToolkit().beep();
                }
            }
        });
    }

    public static void launch() {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // keep the default look and feel
            }
            new Dashboard().setVisible(true);
        });
    }
}
