package b16.engine;

import java.util.Arrays;

/**
 * Fenwick tree (BIT), 1-based. tree[i] giữ tổng đoạn [i - lowbit(i) + 1, i].
 * update và rangeSum đều O(log N). Không giữ mảng giá trị riêng:
 * giá trị cũ = prefix(day) - prefix(day-1), chi phí này được tính vào counter.
 */
public final class FenwickTree extends AbstractSalesIndex {
    private final long[] tree;

    public FenwickTree() { this(DEFAULT_CAPACITY); }

    public FenwickTree(int capacity) {
        super(capacity);
        tree = new long[capacity + 1];
    }

    @Override public String name() { return "Fenwick Tree"; }

    @Override
    protected void doBuild(long[] values) {
        Arrays.fill(tree, 0L);
        for (int i = 0; i < values.length; i++) {
            tree[i + 1] = values[i];
        }
        // dựng tuyến tính O(capacity)
        for (int i = 1; i <= capacity; i++) {
            int j = i + (i & -i);
            if (j <= capacity) {
                tree[j] += tree[i];
            }
        }
        touched = values.length + capacity;
    }

    private long prefix(int i) {
        long sum = 0;
        for (; i > 0; i -= i & -i) {
            sum += tree[i];
            touched++;
            trace(i);
        }
        return sum;
    }

    private void add(int day, long delta) {
        for (int i = day; i <= capacity; i += i & -i) {
            tree[i] += delta;
            touched++;
            trace(i);
        }
    }

    @Override
    protected void doUpdate(int day, long v) {
        long old = prefix(day) - prefix(day - 1);
        add(day, v - old);
    }

    @Override
    protected void doAppend(int day, long v) {
        add(day, v); // ô mới đang là 0
    }

    @Override
    protected long doRangeSum(int l, int r) {
        return prefix(r) - prefix(l - 1);
    }

    @Override protected long memoryBytes() { return OpStats.longArrayBytes(tree.length); }
}
