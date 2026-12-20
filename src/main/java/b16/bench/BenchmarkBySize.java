package b16.bench;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Input-size experiment (report Section 6.6).
 *
 * Runs the same benchmark as BenchmarkRunner for N = 1,000, 10,000 and 100,000 slots,
 * with WIDE query ranges only (where the differences between strategies are largest),
 * 3 workloads x 4 strategies per size = 36 measurements.
 *
 * Method is identical to BenchmarkRunner (same windows, warm-up, p95, correctness check).
 * Index capacity follows N: the smallest power of two >= N + 2,000, which leaves room for the
 * ~1% appends of a 100,000-operation trace (100,000 slots -> 131,072, as in the main benchmark).
 *
 * Run from the project root:  java -cp target/classes b16.bench.BenchmarkBySize
 * Output: data/benchmark_by_size.csv
 */
public final class BenchmarkBySize {

    static final int[] SIZES = {1_000, 10_000, 100_000};

    public static void main(String[] args) throws IOException {
        String[] workloadNames = {"READ_HEAVY", "UPDATE_HEAVY", "MIXED"};
        BenchmarkRunner.Gen[] gens = {WorkloadGenerator::readHeavy, WorkloadGenerator::updateHeavy, WorkloadGenerator::mixed};
        WorkloadGenerator.RangeMode mode = WorkloadGenerator.RangeMode.WIDE;

        List<String> lines = new ArrayList<>();
        lines.add("n,capacity,workload,strategy,query_p95_ns,update_p95_ns,elems_per_query,elems_per_update,memory_bytes,correct");

        for (int n : SIZES) {
            BenchmarkRunner.capacity = nextPowerOfTwo(n + 2_000);

            long[] initial = new long[n];
            Random dr = new Random(BenchmarkRunner.SEED);
            for (int i = 0; i < n; i++) initial[i] = DatasetGenerator.randomValue(dr);

            for (int w = 0; w < gens.length; w++) {
                List<Operation> trace = gens[w].make(n, BenchmarkRunner.OPS, mode, BenchmarkRunner.SEED);
                List<BenchmarkRunner.Window> windows = BenchmarkRunner.toWindows(trace);
                System.out.printf("%n== N=%d (capacity %d), %s, WIDE ==%n", n, BenchmarkRunner.capacity, workloadNames[w]);

                long refChecksum = 0;
                int refSize = 0;
                for (String s : BenchmarkRunner.STRATEGIES) {
                    BenchmarkRunner.warmUp(s, initial, windows);
                    System.gc();
                    long[] out = new long[2];
                    BenchmarkRunner.Result r = BenchmarkRunner.run(s, workloadNames[w], mode, initial, windows,
                            out, refChecksum, refSize);
                    if (s.equals("Naive")) {
                        refChecksum = out[0];
                        refSize = (int) out[1];
                        r = new BenchmarkRunner.Result(r.strategy(), r.workload(), r.mode(), r.queryP95Ns(),
                                r.updateP95Ns(), r.elemsPerQuery(), r.elemsPerUpdate(), r.memoryBytes(), true);
                    }
                    BenchmarkRunner.print(r);
                    lines.add(String.format(Locale.US, "%d,%d,%s,%s,%.1f,%.1f,%.2f,%.2f,%d,%b",
                            n, BenchmarkRunner.capacity, workloadNames[w], r.strategy(),
                            r.queryP95Ns(), r.updateP95Ns(), r.elemsPerQuery(), r.elemsPerUpdate(),
                            r.memoryBytes(), r.correct()));
                }
            }
        }

        Path file = Path.of("data", "benchmark_by_size.csv");
        Files.createDirectories(file.getParent());
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(file))) {
            for (String line : lines) w.println(line);
        }
        System.out.println("\nSaved " + file);
    }

    static int nextPowerOfTwo(int x) {
        int p = 1;
        while (p < x) p <<= 1;
        return p;
    }
}