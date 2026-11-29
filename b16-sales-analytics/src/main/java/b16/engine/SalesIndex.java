package b16.engine;

/**
 * DRAFT interface (chốt ở M1 ngày 2/12). Mọi chiến lược (NaiveScan, PrefixSum,
 * FenwickTree, SegmentTree) cài đặt interface này => pattern Strategy.
 * Quy ước chỉ số: 1-based (khớp ví dụ catalog). Doanh thu dùng long, không dùng double.
 */
public interface SalesIndex {
    void build(long[] values);
    void update(int day, long newValue);
    void append(long value);
    /** Tổng inclusive từ ngày l đến ngày r. */
    long rangeSum(int l, int r);
    OpStats getStats();
}
