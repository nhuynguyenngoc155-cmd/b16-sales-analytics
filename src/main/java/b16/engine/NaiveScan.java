package b16.engine;

import java.util.Arrays;

/** Chuẩn đối chiếu: mọi chiến lược khác phải khớp tuyệt đối. update O(1), rangeSum O(N). */
public final class NaiveScan extends AbstractSalesIndex {
    private final long[] a;

    public NaiveScan() { this(DEFAULT_CAPACITY); }

    public NaiveScan(int capacity) {
        super(capacity);
        a = new long[capacity];
    }

    @Override public String name() { return "Naive Scan"; }

    @Override
    protected void doBuild(long[] values) {
        Arrays.fill(a, 0L);
        System.arraycopy(values, 0, a, 0, values.length);
        touched = values.length;
    }

    @Override
    protected void doUpdate(int day, long v) {
        a[day - 1] = v;
        touched = 1;
        trace(day);
    }

    @Override
    protected void doAppend(int day, long v) {
        a[day - 1] = v;
        touched = 1;
        trace(day);
    }

    @Override
    protected long doRangeSum(int l, int r) {
        long sum = 0;
        for (int i = l - 1; i < r; i++) {
            sum += a[i];
            trace(i + 1);
        }
        touched = r - l + 1;
        return sum;
    }

    @Override protected long memoryBytes() { return OpStats.longArrayBytes(a.length); }
}
