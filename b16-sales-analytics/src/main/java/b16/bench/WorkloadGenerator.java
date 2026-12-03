package b16.bench;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Sinh chuỗi thao tác (workload trace) để replay cho mọi chiến lược.
 * Cùng seed => cùng trace, nên các chiến lược được so sánh trên đúng cùng thao tác.
 * Chỉ số ngày 1-based; mọi query/update đều hợp lệ tại thời điểm thao tác
 * (kích thước dữ liệu tăng dần khi có APPEND).
 */
public final class WorkloadGenerator {

    /** Độ dài đoạn truy vấn. */
    public enum RangeMode {
        /** 1..100 ngày */
        SHORT,
        /** 1..N/10 ngày */
        MEDIUM,
        /** N/2..N ngày (đoạn rộng, bất lợi nhất cho NaiveScan) */
        WIDE,
        /** Chọn ngẫu nhiên đều giữa SHORT, MEDIUM, WIDE */
        VARIED
    }

    public static final int SHORT_MAX_LEN = 100;

    private WorkloadGenerator() { }

    /** ~90% query, ~1% append, ~9% update. */
    public static List<Operation> readHeavy(int initialSize, int ops, RangeMode mode, long seed) {
        return generate(initialSize, ops, 0.90, 0.01, mode, seed);
    }

    /** ~10% query, ~1% append, ~89% update. */
    public static List<Operation> updateHeavy(int initialSize, int ops, RangeMode mode, long seed) {
        return generate(initialSize, ops, 0.10, 0.01, mode, seed);
    }

    /** ~50% query, ~1% append, ~49% update. */
    public static List<Operation> mixed(int initialSize, int ops, RangeMode mode, long seed) {
        return generate(initialSize, ops, 0.50, 0.01, mode, seed);
    }

    /**
     * @param queryRatio  tỉ lệ query trên tổng số thao tác (0..1)
     * @param appendRatio tỉ lệ append trên tổng số thao tác (0..1); phần còn lại là update
     */
    public static List<Operation> generate(int initialSize, int ops, double queryRatio,
                                           double appendRatio, RangeMode mode, long seed) {
        if (initialSize < 1 || initialSize > DatasetGenerator.CAPACITY) {
            throw new IllegalArgumentException("initialSize must be in [1, "
                    + DatasetGenerator.CAPACITY + "], got " + initialSize);
        }
        if (ops < 0) {
            throw new IllegalArgumentException("ops must be >= 0, got " + ops);
        }
        if (queryRatio < 0 || appendRatio < 0 || queryRatio + appendRatio > 1.0 + 1e-9) {
            throw new IllegalArgumentException("need queryRatio >= 0, appendRatio >= 0, "
                    + "queryRatio + appendRatio <= 1");
        }
        if (mode == null) {
            throw new IllegalArgumentException("mode must not be null");
        }

        Random rnd = new Random(seed);
        List<Operation> result = new ArrayList<>(ops);
        int size = initialSize;

        for (int i = 0; i < ops; i++) {
            double roll = rnd.nextDouble();
            if (roll < queryRatio) {
                int len = pickLength(size, mode, rnd);
                int l = randInt(rnd, 1, size - len + 1);
                result.add(Operation.query(l, l + len - 1));
            } else if (roll < queryRatio + appendRatio && size < DatasetGenerator.CAPACITY) {
                result.add(Operation.append(DatasetGenerator.randomValue(rnd)));
                size++;
            } else {
                int day = randInt(rnd, 1, size);
                result.add(Operation.update(day, DatasetGenerator.randomValue(rnd)));
            }
        }
        return result;
    }

    /** Đếm số thao tác theo loại. */
    public static int count(List<Operation> ops, Operation.Type type) {
        int c = 0;
        for (Operation op : ops) {
            if (op.type() == type) {
                c++;
            }
        }
        return c;
    }

    private static int pickLength(int size, RangeMode mode, Random rnd) {
        RangeMode m = mode;
        if (m == RangeMode.VARIED) {
            int k = rnd.nextInt(3);
            m = (k == 0) ? RangeMode.SHORT : (k == 1) ? RangeMode.MEDIUM : RangeMode.WIDE;
        }
        switch (m) {
            case SHORT:
                return randInt(rnd, 1, Math.min(size, SHORT_MAX_LEN));
            case MEDIUM:
                return randInt(rnd, 1, Math.max(1, size / 10));
            default: // WIDE
                return randInt(rnd, Math.max(1, size / 2), size);
        }
    }

    /** Số nguyên ngẫu nhiên trong [lo, hi], cả hai đầu đều nhận. */
    private static int randInt(Random rnd, int lo, int hi) {
        return lo + rnd.nextInt(hi - lo + 1);
    }
}
