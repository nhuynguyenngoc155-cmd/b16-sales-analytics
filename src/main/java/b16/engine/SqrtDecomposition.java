package b16.engine;

import java.util.Arrays;

/**
 * Chiến lược mở rộng thứ 5: sqrt decomposition (chia khối).
 *
 * Mảng giá trị được chia thành các khối liên tiếp dài blockSize ô; mỗi khối giữ sẵn tổng của nó.
 *   - update / append: O(1). Sửa một ô, rồi cộng delta vào tổng khối chứa nó (chạm 2 ô).
 *   - rangeSum: O(blockSize + cap/blockSize). Cộng lẻ các ô ở hai đầu đoạn, cộng các tổng khối ở giữa.
 *     Tệ nhất chạm 2*(blockSize-1) ô lẻ + cap/blockSize tổng khối.
 * Điểm đánh đổi ngược với PrefixSum (update rẻ nhất, query chỉ ở mức vừa), nên nằm giữa Naive và các cây.
 *
 * Chọn blockSize: chi phí query tệ nhất ~ 2B + N/B, nhỏ nhất ở B = sqrt(N/2).
 * Với đoạn rộng (độ dài ~ 0,75N) chi phí trung bình ~ B + 0,75N/B, nhỏ nhất ở B = sqrt(0,75N).
 * BenchmarkExtensions quét B để so công thức với số đo thật.
 *
 * Quy ước vết (trace): ô giá trị ghi bằng chỉ số ngày 1-based; tổng khối thứ b ghi bằng
 * capacity + 1 + b (số "ảo" nằm sau mảng). Có trong IndexFactory.Type.SQRT (khối mặc định 256).
 */
public final class SqrtDecomposition extends AbstractSalesIndex {

    /** ~ sqrt(131072 / 2) = 256, khối nhỏ nhất của chi phí query tệ nhất. */
    public static final int DEFAULT_BLOCK = 256;

    private final int blockSize;
    private final long[] values;   // 0-based: values[day - 1]
    private final long[] blockSum; // blockSum[b] = tổng values[b*B .. (b+1)*B - 1]

    public SqrtDecomposition() { this(DEFAULT_CAPACITY, DEFAULT_BLOCK); }

    public SqrtDecomposition(int capacity) { this(capacity, DEFAULT_BLOCK); }

    public SqrtDecomposition(int capacity, int blockSize) {
        super(capacity);
        if (blockSize < 1) {
            throw new IllegalArgumentException("blockSize must be >= 1, got " + blockSize);
        }
        this.blockSize = blockSize;
        this.values = new long[capacity];
        this.blockSum = new long[(capacity + blockSize - 1) / blockSize];
    }

    public int blockSize() { return blockSize; }

    @Override public String name() { return "Sqrt Decomposition (B=" + blockSize + ")"; }

    @Override
    protected void doBuild(long[] src) {
        Arrays.fill(values, 0L);
        Arrays.fill(blockSum, 0L);
        System.arraycopy(src, 0, values, 0, src.length);
        for (int i = 0; i < src.length; i++) {
            blockSum[i / blockSize] += src[i];
        }
        touched = src.length + blockSum.length;
    }

    @Override
    protected void doUpdate(int day, long v) {
        int i = day - 1;
        int b = i / blockSize;
        blockSum[b] += v - values[i];
        values[i] = v;
        touched = 2;
        trace(day);
        trace(capacity + 1 + b);
    }

    @Override
    protected void doAppend(int day, long v) {
        // ô mới luôn đang là 0, nên delta chính là v
        int i = day - 1;
        int b = i / blockSize;
        values[i] = v;
        blockSum[b] += v;
        touched = 2;
        trace(day);
        trace(capacity + 1 + b);
    }

    @Override
    protected long doRangeSum(int l, int r) {
        int a = l - 1;
        int c = r - 1;
        int ba = a / blockSize;
        int bc = c / blockSize;
        long sum = 0;
        long cells = 0;
        if (ba == bc) {
            for (int i = a; i <= c; i++) {
                sum += values[i];
                trace(i + 1);
            }
            cells = c - a + 1;
        } else {
            int endA = (ba + 1) * blockSize - 1;
            for (int i = a; i <= endA; i++) {
                sum += values[i];
                trace(i + 1);
            }
            cells += endA - a + 1;
            for (int b = ba + 1; b < bc; b++) {
                sum += blockSum[b];
                trace(capacity + 1 + b);
                cells++;
            }
            for (int i = bc * blockSize; i <= c; i++) {
                sum += values[i];
                trace(i + 1);
            }
            cells += c - bc * blockSize + 1;
        }
        touched = cells;
        return sum;
    }

    @Override
    protected long memoryBytes() {
        return OpStats.longArrayBytes(values.length) + OpStats.longArrayBytes(blockSum.length);
    }
}
