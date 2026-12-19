package b16.engine;

/**
 * Interface chung cho 4 chiến lược (pattern Strategy).
 * Quy ước: chỉ số ngày 1-based (khớp ví dụ catalog p.72); doanh thu là long, không âm.
 * Input sai => IllegalArgumentException với message rõ ràng (GUI bắt và hiển thị).
 * append khi đầy dung lượng => IllegalStateException.
 */
public interface SalesIndex {
    /** Dựng index từ values (values[0] là ngày 1). Gọi lại để reset. */
    void build(long[] values);

    /** Sửa doanh thu một ngày. */
    void update(int day, long newValue);

    /** Thêm một ngày mới ở cuối (ngày size()+1). */
    void append(long value);

    /** Bỏ ngày cuối (hoàn tác append). Cần size() >= 2, nếu không IllegalStateException. */
    void removeLast();

    /** Tổng inclusive từ ngày l đến ngày r (1 <= l <= r <= size()). Số ngày = r - l + 1. */
    long rangeSum(int l, int r);

    /** Số ngày hiện có. */
    int size();

    /** Dung lượng tối đa (append không vượt quá). */
    int capacity();

    /** Tên hiển thị trên GUI / báo cáo. */
    String name();

    /** Số liệu của thao tác thành công gần nhất. */
    OpStats getStats();
}
