package b16.bench;

/**
 * Một thao tác trong workload trace. Chỉ số ngày là 1-based.
 * <ul>
 *   <li>QUERY : a = L, b = R (inclusive)</li>
 *   <li>UPDATE: a = day, value = giá trị mới</li>
 *   <li>APPEND: value = doanh thu của ngày mới thêm vào cuối</li>
 * </ul>
 */
public record Operation(Type type, int a, int b, long value) {

    public enum Type { QUERY, UPDATE, APPEND }

    public static Operation query(int l, int r) {
        return new Operation(Type.QUERY, l, r, 0L);
    }

    public static Operation update(int day, long newValue) {
        return new Operation(Type.UPDATE, day, 0, newValue);
    }

    public static Operation append(long value) {
        return new Operation(Type.APPEND, 0, 0, value);
    }
}
