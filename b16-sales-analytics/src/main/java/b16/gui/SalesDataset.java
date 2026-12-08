package b16.gui;

import b16.engine.*;
import java.util.*;
import java.util.function.Supplier;

public class SalesDataset {
    public static final Map<String, Supplier<SalesIndex>> STRATEGIES = new LinkedHashMap<>();
    static {
        STRATEGIES.put("Naive Scan", NaiveScan::new);
        STRATEGIES.put("Prefix Sum", PrefixSum::new);
        STRATEGIES.put("Fenwick Tree", FenwickTree::new);
        STRATEGIES.put("Segment Tree", SegmentTree::new);
    }

    private final List<SalesListener> listeners = new ArrayList<>();
    private final long[] values = new long[AbstractSalesIndex.DEFAULT_CAPACITY];
    private final SalesIndex reference = new NaiveScan();
    private SalesIndex index;
    private String strategy = "Fenwick Tree";
    private int size, l = 1, r = 1;

    public void addListener(SalesListener x) { listeners.add(x); }

    private void fire(SalesEvent e) {
        for (SalesListener x : listeners) x.onSalesChanged(e);
    }

    public void load(long[] data) {
        reference.build(data);
        System.arraycopy(data, 0, values, 0, data.length);
        size = data.length;
        l = 1;
        r = size;
        setStrategy(strategy);
    }

    public void setStrategy(String name) {
        strategy = name;
        if (size == 0) return;
        index = STRATEGIES.get(name).get();
        index.build(Arrays.copyOf(values, size));
        fire(new SalesEvent(SalesEvent.Type.STRATEGY_CHANGED, -1, 0, 0, true,
                StatsSnapshot.of(index.getStats())));
        query(l, r);
    }

    public void update(int day, long value) {
        index.update(day, value);
        StatsSnapshot s = StatsSnapshot.of(index.getStats());
        reference.update(day, value);
        values[day - 1] = value;
        fire(new SalesEvent(SalesEvent.Type.UPDATED, day, 0, 0, true, s));
        query(l, r);
    }

    public void append(long value) {
        index.append(value);
        StatsSnapshot s = StatsSnapshot.of(index.getStats());
        reference.append(value);
        values[size++] = value;
        fire(new SalesEvent(SalesEvent.Type.APPENDED, size, 0, 0, true, s));
        query(l, r);
    }

    public void query(int l, int r) {
        long sum = index.rangeSum(l, r);
        StatsSnapshot s = StatsSnapshot.of(index.getStats());
        boolean ok = sum == reference.rangeSum(l, r);
        this.l = l;
        this.r = r;
        fire(new SalesEvent(SalesEvent.Type.QUERIED, -1, sum, r - l + 1, ok, s));
    }

    public long value(int day) { return values[day - 1]; }
    public int size() { return size; }
    public int l() { return l; }
    public int r() { return r; }
    public String strategy() { return strategy; }
}
