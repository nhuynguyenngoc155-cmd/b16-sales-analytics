package b16.engine;

/**
 * Số liệu đo được của thao tác thành công gần nhất.
 * elementsTouched = số ô mảng / nút cây đã đọc hoặc ghi (scannedOrUpdatedElements).
 * indexMemoryBytes = length * 8 + 16 byte header cho mỗi long[].
 */
public class OpStats {
    public String lastOperation = "none";
    public long elementsTouched;
    public long lastLatencyNanos;
    public long indexMemoryBytes;

    /** Bộ nhớ chính xác của một long[] có length phần tử. */
    public static long longArrayBytes(int length) {
        return length * 8L + 16L;
    }

    @Override
    public String toString() {
        return lastOperation + ": touched=" + elementsTouched
                + ", latency=" + lastLatencyNanos + "ns, memory=" + indexMemoryBytes + "B";
    }
}
