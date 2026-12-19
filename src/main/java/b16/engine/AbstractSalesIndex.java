package b16.engine;

public abstract class AbstractSalesIndex implements SalesIndex {

    /** 2^17 ô: append chỉ là update ô trống kế tiếp. */
    public static final int DEFAULT_CAPACITY = 131_072;

    protected final int capacity;
    protected int size;
    /** Lớp con gán: số ô / nút đã chạm trong thao tác hiện tại. */
    protected long touched;
    private final OpStats stats = new OpStats();
    private final int[] traceBuf = new int[OpStats.MAX_TRACE];
    private int traceLen;
    private boolean traceCut;

    protected AbstractSalesIndex(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1, got " + capacity);
        }
        this.capacity = capacity;
    }

    // ---- các hook cho lớp con ----
    protected abstract void doBuild(long[] values);
    protected abstract void doUpdate(int day, long newValue);
    /** day = size + 1, ô này luôn đang là 0. */
    protected abstract void doAppend(int day, long value);
    protected abstract long doRangeSum(int l, int r);
    protected abstract long memoryBytes();

    /** Lớp con gọi mỗi khi chạm một ô / nút để ghi vết (chỉ giữ MAX_TRACE phần tử đầu). */
    protected final void trace(int node) {
        if (traceLen < traceBuf.length) {
            traceBuf[traceLen++] = node;
        } else {
            traceCut = true;
        }
    }

    private void resetTrace() {
        traceLen = 0;
        traceCut = false;
    }

    // ---- API công khai ----
    @Override
    public final void build(long[] values) {
        if (values == null) {
            throw new IllegalArgumentException("values must not be null");
        }
        if (values.length < 1 || values.length > capacity) {
            throw new IllegalArgumentException("number of days must be in [1, " + capacity
                    + "], got " + values.length);
        }
        for (int i = 0; i < values.length; i++) {
            checkValue(values[i]);
        }
        touched = 0;
        resetTrace();
        long t0 = System.nanoTime();
        doBuild(values);
        size = values.length;
        record("build", t0);
    }

    @Override
    public final void update(int day, long newValue) {
        checkDay(day);
        checkValue(newValue);
        touched = 0;
        resetTrace();
        long t0 = System.nanoTime();
        doUpdate(day, newValue);
        record("update", t0);
    }

    @Override
    public final void append(long value) {
        if (size >= capacity) {
            throw new IllegalStateException("capacity " + capacity + " reached, cannot append");
        }
        checkValue(value);
        touched = 0;
        resetTrace();
        long t0 = System.nanoTime();
        doAppend(size + 1, value);
        size++;
        record("append", t0);
    }

    @Override
    public final void removeLast() {
        if (size <= 1) {
            throw new IllegalStateException("cannot remove the last remaining day");
        }
        touched = 0;
        resetTrace();
        long t0 = System.nanoTime();
        doUpdate(size, 0L); // ô cuối về 0, đúng bất biến "ô trống = 0" của append
        size--;
        record("removeLast", t0);
    }

    @Override
    public final long rangeSum(int l, int r) {
        if (l > r) {
            throw new IllegalArgumentException("L (" + l + ") must be <= R (" + r + ")");
        }
        checkDay(l);
        checkDay(r);
        touched = 0;
        resetTrace();
        long t0 = System.nanoTime();
        long sum = doRangeSum(l, r);
        record("rangeSum", t0);
        return sum;
    }

    @Override public final int size() { return size; }
    @Override public final int capacity() { return capacity; }
    @Override public final OpStats getStats() { return stats; }

    // ---- nội bộ ----
    private void checkDay(int day) {
        if (day < 1 || day > size) {
            throw new IllegalArgumentException("day " + day + " out of range [1, " + size + "]");
        }
    }

    private static void checkValue(long v) {
        if (v < 0) {
            throw new IllegalArgumentException("sales value must be >= 0, got " + v);
        }
    }

    private void record(String op, long t0) {
        stats.lastLatencyNanos = System.nanoTime() - t0;
        stats.lastOperation = op;
        stats.elementsTouched = touched;
        stats.indexMemoryBytes = memoryBytes();
        stats.trace = java.util.Arrays.copyOf(traceBuf, traceLen);
        stats.traceTruncated = traceCut;
    }
}
