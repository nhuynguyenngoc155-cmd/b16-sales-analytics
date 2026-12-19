package b16.engine;

import java.util.Arrays;

/**
 * Segment tree dạng mảng, bottom-up (không đệ quy). Lá ở tree[leaves + day - 1],
 * nút cha = tổng hai con. leaves = lũy thừa của 2 >= capacity => 2*leaves nút.
 * update và rangeSum đều O(log N).
 */
public final class SegmentTree extends AbstractSalesIndex {
    private final int leaves;
    private final long[] tree;

    public SegmentTree() { this(DEFAULT_CAPACITY); }

    public SegmentTree(int capacity) {
        super(capacity);
        int p = 1;
        while (p < capacity) {
            p <<= 1;
        }
        leaves = p;
        tree = new long[2 * leaves];
    }

    @Override public String name() { return "Segment Tree"; }

    @Override
    protected void doBuild(long[] values) {
        Arrays.fill(tree, 0L);
        System.arraycopy(values, 0, tree, leaves, values.length);
        for (int i = leaves - 1; i >= 1; i--) {
            tree[i] = tree[2 * i] + tree[2 * i + 1];
        }
        touched = values.length + leaves - 1;
    }

    private void set(int day, long v) {
        int p = leaves + day - 1;
        tree[p] = v;
        touched = 1;
        trace(p);
        for (p >>= 1; p >= 1; p >>= 1) {
            tree[p] = tree[2 * p] + tree[2 * p + 1];
            touched++;
            trace(p);
        }
    }

    @Override protected void doUpdate(int day, long v) { set(day, v); }

    @Override protected void doAppend(int day, long v) { set(day, v); }

    @Override
    protected long doRangeSum(int l, int r) {
        long sum = 0;
        int lo = l - 1 + leaves;   // nửa mở [lo, hi)
        int hi = r + leaves;
        while (lo < hi) {
            if ((lo & 1) == 1) {
                trace(lo);
                sum += tree[lo++];
                touched++;
            }
            if ((hi & 1) == 1) {
                sum += tree[--hi];
                touched++;
                trace(hi);
            }
            lo >>= 1;
            hi >>= 1;
        }
        return sum;
    }

    @Override protected long memoryBytes() { return OpStats.longArrayBytes(tree.length); }
}
