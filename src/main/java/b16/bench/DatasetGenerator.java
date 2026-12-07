package b16.bench;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

/**
 * Sinh dữ liệu doanh thu theo ngày (đơn vị VND, kiểu long, không dùng double).
 * Cùng seed thì luôn ra cùng dữ liệu, nên benchmark lặp lại được.
 */
public final class DatasetGenerator {

    public static final int SIZE_SMALL = 5;
    public static final int SIZE_MEDIUM = 1_000;
    public static final int SIZE_LARGE = 100_000;
    /** 2^17: dung lượng cây dựng sẵn để append chỉ là update ô trống kế tiếp. */
    public static final int CAPACITY = 131_072;

    public static final long MIN_SALES = 1_000_000L;
    public static final long MAX_SALES = 50_000_000L;

    private DatasetGenerator() { }

    /** Ví dụ của catalog (p.72): [5, 2, 7, 3, 4]. */
    public static long[] catalogExample() {
        return new long[] {5, 2, 7, 3, 4};
    }

    /** Doanh thu ngẫu nhiên trong [MIN_SALES, MAX_SALES]. */
    public static long randomValue(Random rnd) {
        return MIN_SALES + (long) (rnd.nextDouble() * (MAX_SALES - MIN_SALES + 1));
    }

    public static long[] generate(int n, long seed) {
        if (n < 1 || n > CAPACITY) {
            throw new IllegalArgumentException("n must be in [1, " + CAPACITY + "], got " + n);
        }
        Random rnd = new Random(seed);
        long[] values = new long[n];
        for (int i = 0; i < n; i++) {
            values[i] = randomValue(rnd);
        }
        return values;
    }

    public static long[] small(long seed)  { return generate(SIZE_SMALL, seed); }
    public static long[] medium(long seed) { return generate(SIZE_MEDIUM, seed); }
    public static long[] large(long seed)  { return generate(SIZE_LARGE, seed); }

    /** Ghi ra CSV (day,sales), ngày bắt đầu từ 1. */
    public static void writeCsv(long[] values, Path path) throws IOException {
        try (BufferedWriter w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            w.write("day,sales");
            w.newLine();
            for (int i = 0; i < values.length; i++) {
                w.write((i + 1) + "," + values[i]);
                w.newLine();
            }
        }
    }
}
