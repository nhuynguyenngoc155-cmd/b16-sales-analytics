package b16.engine;

import java.util.Arrays;

/**
 * Nền tảng tối ưu đọc: prefix[i] = tổng ngày 1..i, prefix[0] = 0.
 * rangeSum O(1) (2 lookup); update O(N) vì phải dựng lại phần đuôi.
 * Không giữ mảng giá trị riêng: giá trị cũ = prefix[day] - prefix[day-1].
 */
public final class PrefixSum extends AbstractSalesIndex {
    private final long[] prefix;

    public PrefixSum() { this(DEFAULT_CAPACITY); }

    public PrefixSum(int capacity) {
        super(capacity);
        prefix = new long[capacity + 1];
    }

    @Override public String name() { return "Prefix Sum"; }

    @Override
    protected void doBuild(long[] values) {
        Arrays.fill(prefix, 0L);
        for (int i = 0; i < values.length; i++) {
            prefix[i + 1] = prefix[i] + values[i];
        }
        touched = values.length;
    }

    @Override
    protected void doUpdate(int day, long v) {
        long delta = v - (prefix[day] - prefix[day - 1]); // 2 lần đọc
        trace(day - 1);
        for (int i = day; i <= size; i++) {
            prefix[i] += delta;
            trace(i);
        }
        touched = 2 + (size - day + 1);
    }

    @Override
    protected void doAppend(int day, long v) {
        prefix[day] = prefix[day - 1] + v;
        trace(day - 1);
        trace(day);
        touched = 2; // 1 đọc + 1 ghi
    }

    @Override
    protected long doRangeSum(int l, int r) {
        touched = 2;
        trace(l - 1);
        trace(r);
        return prefix[r] - prefix[l - 1];
    }

    @Override protected long memoryBytes() { return OpStats.longArrayBytes(prefix.length); }
}
