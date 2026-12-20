package b16.gui;

import b16.bench.DatasetGenerator;
import b16.engine.IndexFactory;

import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;

/**
 * Controls: dataset size, strategy, inclusive [L, R], single-day editor, append, undo/redo.
 * Every engine error (L > R, day out of range, negative value, capacity full) is caught here
 * and shown as a message instead of crashing.
 */
final class ControlBar extends JPanel implements SalesListener {
    static final long SEED = 2026L;
    private static final String[] DATASETS = {"Catalog example (5 days)", "1,000 days", "100,000 days"};

    private final SalesDataset data;
    private final JComboBox<String> dataset = new JComboBox<>(DATASETS);
    private final JComboBox<IndexFactory.Type> strategy = new JComboBox<>(IndexFactory.Type.values());
    private final SpinnerNumberModel lModel = new SpinnerNumberModel(1, 1, 1, 1);
    private final SpinnerNumberModel rModel = new SpinnerNumberModel(1, 1, 1, 1);
    private final SpinnerNumberModel dayModel = new SpinnerNumberModel(1, 1, 1, 1);
    private final JTextField newValue = new JTextField(9);
    private final JTextField appendValue = new JTextField(9);
    private final JButton undo = new JButton("Undo");
    private final JButton redo = new JButton("Redo");
    private final JLabel status = new JLabel(" ");
    private boolean syncing;
    private String pending;

    ControlBar(SalesDataset data) {
        this.data = data;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBackground(Theme.PANEL);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.LINE),
                BorderFactory.createEmptyBorder(4, 6, 4, 6)));

        strategy.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object v, int i, boolean s, boolean f) {
                super.getListCellRendererComponent(list, v, i, s, f);
                if (v instanceof IndexFactory.Type) {
                    setText(((IndexFactory.Type) v).displayName());
                }
                return this;
            }
        });
        strategy.setSelectedItem(IndexFactory.Type.FENWICK);

        JSpinner lSpin = spinner(lModel, 7);
        JSpinner rSpin = spinner(rModel, 7);
        JSpinner daySpin = spinner(dayModel, 7);
        JButton query = button("Query", true);
        JButton update = button("Update day", true);
        JButton append = button("Append day", false);

        JPanel row1 = row();
        row1.add(label("Dataset"));
        row1.add(dataset);
        row1.add(label("Strategy"));
        row1.add(strategy);
        row1.add(separator());
        row1.add(label("L"));
        row1.add(lSpin);
        row1.add(label("R"));
        row1.add(rSpin);
        row1.add(query);
        row1.add(separator());
        row1.add(undo);
        row1.add(redo);

        JPanel row2 = row();
        row2.add(label("Edit day"));
        row2.add(daySpin);
        row2.add(label("new value"));
        row2.add(newValue);
        row2.add(update);
        row2.add(separator());
        row2.add(label("Append value"));
        row2.add(appendValue);
        row2.add(append);
        row2.add(separator());
        status.setFont(Theme.SMALL);
        row2.add(status);

        add(row1);
        add(row2);

        dataset.addActionListener(e -> loadSelected());
        strategy.addActionListener(e -> {
            if (!syncing) {
                act(() -> data.setStrategy((IndexFactory.Type) strategy.getSelectedItem()));
            }
        });
        ActionListener doQuery = e -> act(() -> data.query((Integer) lModel.getValue(), (Integer) rModel.getValue()));
        query.addActionListener(doQuery);
        ((JSpinner.DefaultEditor) lSpin.getEditor()).getTextField().addActionListener(doQuery);
        ((JSpinner.DefaultEditor) rSpin.getEditor()).getTextField().addActionListener(doQuery);
        ActionListener doUpdate = e -> act(() -> data.update((Integer) dayModel.getValue(), parse(newValue)));
        update.addActionListener(doUpdate);
        newValue.addActionListener(doUpdate);
        ActionListener doAppend = e -> act(() -> data.append(parse(appendValue)));
        append.addActionListener(doAppend);
        appendValue.addActionListener(doAppend);
        undo.addActionListener(e -> act(data::undo));
        redo.addActionListener(e -> act(data::redo));
        for (JComponent c : new JComponent[] {undo, redo}) {
            c.setFont(Theme.BASE);
        }
    }

    void loadSelected() {
        int i = dataset.getSelectedIndex();
        long[] values = i == 0 ? DatasetGenerator.catalogExample()
                : i == 1 ? DatasetGenerator.medium(SEED) : DatasetGenerator.large(SEED);
        act(() -> data.load(DATASETS[i], values));
    }

    private void act(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException | IllegalStateException ex) {
            status.setForeground(Theme.BAD);
            status.setText(ex.getMessage());
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid input", JOptionPane.WARNING_MESSAGE);
        }
    }

    private static long parse(JTextField field) {
        String s = field.getText().trim().replaceAll("[\\s.,_]", "");
        if (s.isEmpty()) {
            throw new IllegalArgumentException("Type a sales value first (whole VND, e.g. 10 or 1500000).");
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("\"" + field.getText().trim()
                    + "\" is not a whole number. Sales are whole VND, e.g. 10 or 1500000.");
        }
    }

    @Override
    public void onSalesChanged(SalesEvent e) {
        syncing = true;
        int n = data.size();
        lModel.setMaximum(n);
        rModel.setMaximum(n);
        dayModel.setMaximum(n);
        if ((Integer) dayModel.getValue() > n) {
            dayModel.setValue(n);
        }
        lModel.setValue(data.l());
        rModel.setValue(data.r());
        strategy.setSelectedItem(data.strategy());
        undo.setEnabled(data.canUndo());
        redo.setEnabled(data.canRedo());
        status.setForeground(Theme.MUTED);
        if (e.type() == SalesEvent.Type.QUERIED) {
            status.setText(pending != null ? pending + "  ·  " + e.message() : e.message());
            pending = null;
        } else {
            pending = e.message();
            status.setText(pending);
        }
        syncing = false;
    }

    private JSpinner spinner(SpinnerNumberModel model, int columns) {
        JSpinner s = new JSpinner(model);
        JSpinner.NumberEditor ed = new JSpinner.NumberEditor(s, "#");
        ed.getTextField().setColumns(columns);
        ed.getTextField().setHorizontalAlignment(SwingConstants.RIGHT);
        s.setEditor(ed);
        s.setFont(Theme.BASE);
        return s;
    }

    private JButton button(String text, boolean primary) {
        JButton b = new JButton(text);
        b.setFont(primary ? Theme.BOLD : Theme.BASE);
        return b;
    }

    private JPanel row() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        p.setBackground(Theme.PANEL);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    private JLabel label(String s) {
        JLabel l = new JLabel(s);
        l.setFont(Theme.BASE);
        l.setForeground(Theme.MUTED);
        return l;
    }

    private JSeparator separator() {
        JSeparator s = new JSeparator(SwingConstants.VERTICAL);
        s.setPreferredSize(new java.awt.Dimension(1, 22));
        s.setForeground(Theme.LINE);
        return s;
    }
}
