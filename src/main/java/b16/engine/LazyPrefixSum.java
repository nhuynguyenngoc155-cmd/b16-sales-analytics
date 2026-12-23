package b16.engine;

import java.util.Arrays;

/**
 * Prefix sum "lười": giữ mảng giá trị a[] và mảng prefix P[], nhưng chỉ tin P[0..valid].
 *   - update / append: O(1). Ghi a[day], rồi hạ valid xuống tối đa day - 1 (phần đuôi P bị coi là cũ).
 *   - rangeSum(l, r): nếu r > valid thì tính bù P[valid+1..r] một lần (O(r - valid)), sau đó O(1).
 *
 * So với PrefixSum thường (mỗi update tốn O(N - day) ngay lập tức):
 *   - nhiều update liên tiếp rồi mới query: chỉ trả giá dựng lại MỘT lần cho cả loạt;
 *   - update ở gần cuối mảng hầu như miễn phí, vì phần đuôi ngắn;
 *   - tệ nhất (xen kẽ update đầu mảng và query cuối mảng) vẫn là O(N) mỗi cặp, như PrefixSum.
 * Phân tích khấu hao: mỗi ô P[i] bị tính lại tối đa một lần sau mỗi update làm hỏng nó, nên tổng
 * công dựng lại <= tổng số update * N, nhưng trong loạt k update liên tiếp trước một query chỉ tốn N.
 *
 * Quy ước vết: ô giá trị ghi bằng chỉ số ngày; ô prefix P[i] ghi bằng capacity + 1 + i.
 */
public final class LazyPrefixSum extends AbstractSalesIndex {
    private final long[] a;       // a[1..capacity]
    private final long[] prefix;  // prefix[0..capacity]
    private int valid;            // prefix[0..valid] đúng; luôn <= size

    public LazyPrefixSum() { this(DEFAULT_CAPACITY); }

    public LazyPrefixSum(int capacity) {
        super(capacity);
        a = new long[capacity + 1];
        prefix = new long[capacity + 1];
    }

    @Override public String name() { return "Lazy Prefix Sum"; }

    @Override
    protected void doBuild(long[] values) {
        Arrays.fill(a, 0L);
        Arrays.fill(prefix, 0L);
        for (int i = 0; i < values.length; i++) {
            a[i + 1] = values[i];
            prefix[i + 1] = prefix[i] + values[i];
        }
        valid = values.length;
        touched = values.length;
    }

    @Override
    protected void doUpdate(int day, long v) {
        a[day] = v;
        if (day - 1 < valid) {
            valid = day - 1;
        }
        touched = 1;
        trace(day);
    }

    @Override
    protected void doAppend(int day, long v) {
        doUpdate(day, v);
    }

    @Override
    protected long doRangeSum(int l, int r) {
        for (int i = valid + 1; i <= r; i++) {
            prefix[i] = prefix[i - 1] + a[i];
            touched++;
            trace(capacity + 1 + i);
        }
        if (r > valid) {
            valid = r;
        }
        touched += 2; // đọc P[r], P[l-1]
        trace(capacity + 1 + (l - 1));
        trace(capacity + 1 + r);
        return prefix[r] - prefix[l - 1];
    }

    /** Số ô prefix đang hợp lệ (để test và thí nghiệm quan sát độ "lười"). */
    public int validPrefix() { return valid; }

    @Override
    protected long memoryBytes() {
        return OpStats.longArrayBytes(a.length) + OpStats.longArrayBytes(prefix.length);
    }
}
