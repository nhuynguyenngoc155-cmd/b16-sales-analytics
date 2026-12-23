package b16.bench;

import b16.engine.IndexFactory;
import b16.engine.SalesIndex;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;

/**
 * Thực nghiệm cho hai chiến lược "lười":
 *   batch    : k update rải đều, rồi 1 query rộng (lặp nhiều chu kỳ). Hỏi: k bao nhiêu thì PrefixSum
 *              thường thua LazyPrefixSum, và LazyPrefixSum so với cây thế nào?
 *   rangeadd : cộng một đoạn dài L. Cây thường phải làm L update điểm, LazySegmentTree làm 1 rangeAdd.
 *
 * Chạy: java -cp target/classes b16.bench.BenchmarkLazy [all|batch|rangeadd]
 * Ghi: data/ext_lazy_batch.csv, data/ext_lazy_rangeadd.csv (số phần tử chạm là xác định; thời gian là
 * trung vị của REPEATS lần, nhiễu cỡ vài chục ns với mức nhỏ).
 */
public final class BenchmarkLazy {
    private static final int N = 100_000;
    private static final int REPEATS = 5;
    private static final long SEED = 20261221L;

    private BenchmarkLazy() { }

    public static void main(String[] args) throws IOException {
        String which = args.length > 0 ? args[0] : "all";
        Files.createDirectories(Path.of("data"));
        if (which.equals("all") || which.equals("batch")) {
            batch();
        }
    }

    private static long[] initial() {
        Random rnd = new Random(SEED);
        long[] v = new long[N];
        for (int i = 0; i < N; i++) {
            v[i] = rnd.nextInt(100_000);
        }
        return v;
    }

    private static long median(long[] a) {
        long[] c = a.clone();
        Arrays.sort(c);
        return c[c.length / 2];
    }

    // ---------------- batch ----------------
    private static final IndexFactory.Type[] BATCH_TYPES = {
        IndexFactory.Type.PREFIX, IndexFactory.Type.LAZY_PREFIX, IndexFactory.Type.FENWICK,
        IndexFactory.Type.SEGMENT, IndexFactory.Type.SQRT};

    private static void batch() throws IOException {
        int[] ks = {1, 2, 4, 8, 16, 32, 64, 128, 256, 1024};
        long[] init = initial();
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(
                Path.of("data/ext_lazy_batch.csv"), StandardCharsets.UTF_8))) {
            out.println("batch_k,strategy,ns_per_cycle,elems_per_cycle,correct");
            System.out.println("batch: k update rải đều + 1 query [1..N] mỗi chu kỳ");
            for (int k : ks) {
                int cycles = Math.max(40, 4000 / k);
                long refChecksum = 0;
                for (IndexFactory.Type t : BATCH_TYPES) {
                    long[] times = new long[REPEATS];
                    long elems = 0, checksum = 0;
                    for (int rep = -1; rep < REPEATS; rep++) { // rep = -1: khởi động, bỏ qua
                        SalesIndex idx = IndexFactory.create(t, 131_072);
                        idx.build(init.clone());
                        Random rnd = new Random(SEED + k);
                        long el = 0, cs = 0;
                        long t0 = System.nanoTime();
                        for (int c = 0; c < cycles; c++) {
                            for (int j = 0; j < k; j++) {
                                idx.update(1 + rnd.nextInt(N), rnd.nextInt(100_000));
                                el += idx.getStats().elementsTouched;
                            }
                            cs += idx.rangeSum(1, N);
                            el += idx.getStats().elementsTouched;
                        }
                        long dt = System.nanoTime() - t0;
                        if (rep >= 0) {
                            times[rep] = dt / cycles;
                        }
                        elems = el / cycles;
                        checksum = cs;
                    }
                    if (t == BATCH_TYPES[0]) {
                        refChecksum = checksum;
                    }
                    boolean ok = checksum == refChecksum;
                    out.printf("%d,%s,%d,%d,%b%n", k, t.name(), median(times), elems, ok);
                    System.out.printf("  k=%-5d %-13s %10d ns/chu kỳ %10d phần tử/chu kỳ %s%n",
                            k, t.name(), median(times), elems, ok ? "OK" : "SAI");
                }
            }
        }
    }
}
