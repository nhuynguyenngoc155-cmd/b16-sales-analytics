package b16.gui;

import b16.engine.AppendCommand;
import b16.engine.CommandHistory;
import b16.engine.IndexFactory;
import b16.engine.NaiveScan;
import b16.engine.SalesIndex;
import b16.engine.UpdateCommand;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Observer pattern, subject side. Holds the daily values, the active strategy, the NaiveScan
 * reference and the current [L, R]. Every change notifies all SalesListener views.
 * Days are 1-based, like the engine. Call from the Swing event thread only.
 */
public class SalesDataset {

    private final List<SalesListener> listeners = new ArrayList<>();
    private final CommandHistory history = new CommandHistory();

    private long[] values = new long[0];
    private int size;
    private int capacity;
    private SalesIndex index;
    private SalesIndex reference;
    private IndexFactory.Type strategy = IndexFactory.Type.FENWICK;
    private String datasetName = "";

    private int l = 1;
    private int r = 1;
    private long lastSum;
    private boolean lastVerified = true;
    private StatsSnapshot lastEdit;
    private StatsSnapshot lastQuery;
    private String lastEditText = "";
    private int lastEditDay;

    /** Small sets get a small index so the trace view can draw every cell. */
    public static int capacityFor(int n) {
        if (n <= 12) {
            return 16;
        }
        int p = 1;
        while (p < n + 2_000) {
            p <<= 1;
        }
        return p;
    }

    public void addListener(SalesListener x) { listeners.add(x); }

    private void fire(SalesEvent.Type type, int day, String message) {
        SalesEvent e = new SalesEvent(type, day, message);
        for (SalesListener x : listeners) {
            x.onSalesChanged(e);
        }
    }

    public void load(String name, long[] data) {
        int cap = capacityFor(data.length);
        SalesIndex ref = new NaiveScan(cap);
        ref.build(data);
        capacity = cap;
        reference = ref;
        values = Arrays.copyOf(data, cap);
        size = data.length;
        datasetName = name;
        history.clear();
        lastEdit = null;
        lastEditText = "";
        lastEditDay = 0;
        l = 1;
        r = size;
        rebuildIndex();
        fire(SalesEvent.Type.LOADED, 0, "Loaded " + name);
        query(l, r);
    }

    public void setStrategy(IndexFactory.Type type) {
        strategy = type;
        if (size == 0) {
            return;
        }
        rebuildIndex();
        history.clear();
        fire(SalesEvent.Type.STRATEGY_CHANGED, 0, "Strategy: " + type.displayName());
        query(l, r);
    }

    private void rebuildIndex() {
        SalesIndex next = IndexFactory.create(strategy, capacity);
        next.build(Arrays.copyOf(values, size));
        index = next;
        lastEdit = StatsSnapshot.of(index.getStats());
        lastEditText = "build " + size + " days";
    }

    public void update(int day, long value) {
        MirroredEdit cmd = new MirroredEdit(new UpdateCommand(index, day, value),
                new UpdateCommand(reference, day, value), day);
        history.execute(cmd);
        afterEdit(SalesEvent.Type.UPDATED, cmd.day(), cmd.describe());
    }

    public void append(long value) {
        MirroredEdit cmd = new MirroredEdit(new AppendCommand(index, value),
                new AppendCommand(reference, value), size + 1);
        history.execute(cmd);
        afterEdit(SalesEvent.Type.APPENDED, cmd.day(), cmd.describe());
    }

    public void undo() {
        MirroredEdit cmd = (MirroredEdit) history.undo();
        afterEdit(SalesEvent.Type.UNDONE, cmd.day(), "undo " + cmd.describe());
    }

    public void redo() {
        MirroredEdit cmd = (MirroredEdit) history.redo();
        afterEdit(SalesEvent.Type.REDONE, cmd.day(), "redo " + cmd.describe());
    }

    private void afterEdit(SalesEvent.Type type, int day, String text) {
        lastEdit = StatsSnapshot.of(index.getStats());
        lastEditText = text;
        lastEditDay = day;
        size = reference.size();
        if (day >= 1 && day <= size) {
            values[day - 1] = reference.rangeSum(day, day);
        } else if (day >= 1 && day <= capacity) {
            values[day - 1] = 0;
        }
        if (r > size) {
            r = size;
        }
        if (l > r) {
            l = r;
        }
        fire(type, day, text);
        query(l, r);
    }

    public void query(int newL, int newR) {
        long sum = index.rangeSum(newL, newR);
        lastQuery = StatsSnapshot.of(index.getStats());
        lastVerified = sum == reference.rangeSum(newL, newR);
        lastSum = sum;
        l = newL;
        r = newR;
        fire(SalesEvent.Type.QUERIED, 0, "rangeSum(" + newL + ", " + newR + ") = " + sum);
    }

    public long value(int day) { return values[day - 1]; }
    public long[] valuesCopy() { return Arrays.copyOf(values, size); }
    public int size() { return size; }
    public int capacity() { return capacity; }
    public String datasetName() { return datasetName; }
    public IndexFactory.Type strategy() { return strategy; }
    public int l() { return l; }
    public int r() { return r; }
    public long lastSum() { return lastSum; }
    public boolean lastVerified() { return lastVerified; }
    public StatsSnapshot lastEdit() { return lastEdit; }
    public StatsSnapshot lastQuery() { return lastQuery; }
    public String lastEditText() { return lastEditText; }
    public int lastEditDay() { return lastEditDay; }
    public boolean canUndo() { return history.canUndo(); }
    public boolean canRedo() { return history.canRedo(); }
}
