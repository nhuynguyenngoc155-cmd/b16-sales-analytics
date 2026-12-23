package b16.bench;

import b16.engine.FenwickTree;
import b16.engine.NaiveScan;
import b16.engine.PrefixSum;
import b16.engine.SalesIndex;
import b16.engine.SegmentTree;
import b16.engine.SqrtDecomposition;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Supplier;

/**
 * Extension experiments for the report (Analysis section). Four experiments, one CSV each:
 *
 *   blocksize    : sweep the block size B of SqrtDecomposition, compare with the cost model.
 *   rangelen     : sweep the query range length 1..N, find where the trees start to beat Naive.
 *   updateratio  : sweep the fraction of updates, find where PrefixSum starts to lose to the trees,
 *                  compare with the break-even predicted from elements touched.
 *   updatepos    : updates at the head / tail / uniform / hot days: best, average, worst case.
 *
 * Run from the project root:  java -cp target/classes b16.bench.BenchmarkExtensions [all|blocksize|rangelen|updateratio|updatepos]
 * Output: data/ext_*.csv
 *
 * METHOD: identical to BenchmarkRunner (same windows of 250 operations grouped APPEND, QUERY, UPDATE,
 * same warm-up, p95 of group averages, each timed pass repeated 5 times and the median reported, elements touched counted in a separate untimed pass, checksum
 * compared with NaiveScan). It reuses BenchmarkRunner.toWindows and BenchmarkRunner.p95.
 * Extra metric: mean_ns_per_op = total timed time / number of timed operations, which is the number
 * to use when a workload mixes queries and updates (a p95 of one kind alone hides the other kind).
 * Elements touched are deterministic; timings depend on the machine, so conclusions in the report
 * should be argued from elements touched and confirmed with timings.
 */
public final class BenchmarkExtensions {

    static final int N = 100_000;
    static final int CAP = DatasetGenerator.CAPACITY;
    static final int WARMUP_OPS = 3_000;
    /** Timed passes per measurement; the median is reported. */
    static final int REPEATS = 5;
    static final long SEED = BenchmarkRunner.SEED;

    static volatile long sink;

    // ---------- strategy list ----------
    record Named(String name, Supplier<SalesIndex> make) { }

    static Named naive()   { return new Named("Naive",   () -> new NaiveScan(CAP)); }
    static Named prefix()  { return new Named("Prefix",  () -> new PrefixSum(CAP)); }
    static Named fenwick() { return new Named("Fenwick", () -> new FenwickTree(CAP)); }
    static Named segment() { return new Named("Segment", () -> new SegmentTree(CAP)); }
    static Named sqrt(int b) { return new Named("Sqrt" + b, () -> new SqrtDecomposition(CAP, b)); }

    /** Naive must be first: it is the reference for the checksum. */
    static List<Named> allStrategies() {
        return List.of(naive(), prefix(), fenwick(), segment(), sqrt(SqrtDecomposition.DEFAULT_BLOCK));
    }

    // ---------- one measurement ----------
    record Metrics(double meanNsPerOp, double queryP95Ns, double updateP95Ns,
                   double elemsPerQuery, double elemsPerUpdate, double elemsPerOp,
                   long memoryBytes, long checksum, int finalSize) { }

    record Row(String strategy, Metrics m, boolean correct) { }

    /** Runs every strategy on the same trace; the first one is the reference. */
    static List<Row> runAll(List<Named> strategies, long[] initial, List<Operation> trace) {
        List<BenchmarkRunner.Window> windows = BenchmarkRunner.toWindows(trace);
        List<Row> rows = new ArrayList<>();
        long refChecksum = 0;
        int refSize = 0;
        for (int i = 0; i < strategies.size(); i++) {
            Named s = strategies.get(i);
            warmUp(s, initial, windows);
            System.gc();
            Metrics m = measure(s, initial, windows);
            if (i == 0) {
                refChecksum = m.checksum();
                refSize = m.finalSize();
            }
            rows.add(new Row(s.name(), m, m.checksum() == refChecksum && m.finalSize() == refSize));
        }
        return rows;
    }

    static void warmUp(Named s, long[] initial, List<BenchmarkRunner.Window> windows) {
        SalesIndex idx = s.make().get();
        idx.build(initial.clone());
        int done = 0;
        long acc = 0;
        for (BenchmarkRunner.Window w : windows) {
            for (Operation op : w.appends()) { idx.append(op.value()); done++; }
            for (Operation op : w.queries()) { acc += idx.rangeSum(op.a(), op.b()); done++; }
            for (Operation op : w.updates()) { idx.update(op.a(), op.value()); done++; }
            if (done >= WARMUP_OPS) break;
        }
        sink = acc;
    }

    static Metrics measure(Named s, long[] initial, List<BenchmarkRunner.Window> windows) {
        // Pass A: untimed. Checksum + elements touched + memory.
        SalesIndex idx = s.make().get();
        idx.build(initial.clone());
        long memAfterBuild = idx.getStats().indexMemoryBytes;
        long checksum = 0, touchedQ = 0, touchedU = 0, nQ = 0, nU = 0;
        for (BenchmarkRunner.Window w : windows) {
            for (Operation op : w.appends()) idx.append(op.value());
            for (Operation op : w.queries()) {
                checksum += idx.rangeSum(op.a(), op.b());
                touchedQ += idx.getStats().elementsTouched;
                nQ++;
            }
            for (Operation op : w.updates()) {
                idx.update(op.a(), op.value());
                touchedU += idx.getStats().elementsTouched;
                nU++;
            }
        }
        long memory = Math.max(memAfterBuild, idx.getStats().indexMemoryBytes);
        int finalSize = idx.size();

        // Pass B: timed, no stats reads inside the timed region. Repeated REPEATS times on a fresh
        // instance; the reported timings are the medians, because a single run at ~100 ns per
        // operation is dominated by timer and scheduling noise.
        double[] mean = new double[REPEATS], qp = new double[REPEATS], up = new double[REPEATS];
        for (int rep = 0; rep < REPEATS; rep++) {
            idx = s.make().get();
            idx.build(initial.clone());
            List<Double> qSamples = new ArrayList<>(), uSamples = new ArrayList<>();
            long acc = 0;
            double totalNs = 0;
            for (BenchmarkRunner.Window w : windows) {
                for (Operation op : w.appends()) idx.append(op.value());
                Operation[] qs = w.queries();
                if (qs.length > 0) {
                    long t0 = System.nanoTime();
                    for (Operation op : qs) acc += idx.rangeSum(op.a(), op.b());
                    long dt = System.nanoTime() - t0;
                    totalNs += dt;
                    qSamples.add(dt / (double) qs.length);
                }
                Operation[] us = w.updates();
                if (us.length > 0) {
                    long t0 = System.nanoTime();
                    for (Operation op : us) idx.update(op.a(), op.value());
                    long dt = System.nanoTime() - t0;
                    totalNs += dt;
                    uSamples.add(dt / (double) us.length);
                }
            }
            sink = acc;
            mean[rep] = (nQ + nU) == 0 ? 0 : totalNs / (nQ + nU);
            qp[rep] = BenchmarkRunner.p95(qSamples);
            up[rep] = BenchmarkRunner.p95(uSamples);
        }

        long timedOps = nQ + nU;
        return new Metrics(
                median(mean), median(qp), median(up),
                nQ == 0 ? 0 : touchedQ / (double) nQ,
                nU == 0 ? 0 : touchedU / (double) nU,
                timedOps == 0 ? 0 : (touchedQ + touchedU) / (double) timedOps,
                memory, checksum, finalSize);
    }

    static double median(double[] a) {
        double[] c = a.clone();
        java.util.Arrays.sort(c);
        return c[c.length / 2];
    }

    static long[] initialData() {
        return DatasetGenerator.generate(N, SEED);
    }

    // ================= Experiment 1: block size =================
    static void blockSize() throws IOException {
        System.out.println("\n##### EXPERIMENT 1: block size B of SqrtDecomposition #####");
        long[] initial = initialData();
        int[] blocks = {16, 32, 64, 128, 181, 256, 362, 512, 1024, 2048};
        WorkloadGenerator.RangeMode[] modes = {WorkloadGenerator.RangeMode.SHORT,
                WorkloadGenerator.RangeMode.WIDE, WorkloadGenerator.RangeMode.VARIED};
        List<String> csv = new ArrayList<>();
        csv.add("range,block_size,query_p95_ns,update_p95_ns,elems_per_query,elems_per_update,"
                + "model_worst_elems_per_query,memory_bytes,correct");
        for (WorkloadGenerator.RangeMode mode : modes) {
            List<Operation> trace = WorkloadGenerator.mixed(N, 40_000, mode, SEED);
            List<Named> strategies = new ArrayList<>();
            strategies.add(naive());
            for (int b : blocks) strategies.add(sqrt(b));
            List<Row> rows = runAll(strategies, initial, trace);
            System.out.printf("%n-- range mode %s --%n", mode);
            System.out.println("B        | elems/query | worst-case model | query p95 ns | elems/update | correct");
            double bestElems = Double.MAX_VALUE;
            int bestB = -1;
            for (int i = 1; i < rows.size(); i++) {
                int b = blocks[i - 1];
                Metrics m = rows.get(i).m();
                long model = 2L * (b - 1) + (N + b - 1) / b;
                System.out.printf(Locale.US, "%-8d | %11.1f | %16d | %12.0f | %12.1f | %s%n",
                        b, m.elemsPerQuery(), model, m.queryP95Ns(), m.elemsPerUpdate(),
                        rows.get(i).correct() ? "OK" : "MISMATCH");
                csv.add(String.format(Locale.US, "%s,%d,%.1f,%.1f,%.2f,%.2f,%d,%d,%b",
                        mode, b, m.queryP95Ns(), m.updateP95Ns(), m.elemsPerQuery(),
                        m.elemsPerUpdate(), model, m.memoryBytes(), rows.get(i).correct()));
                if (m.elemsPerQuery() < bestElems) {
                    bestElems = m.elemsPerQuery();
                    bestB = b;
                }
            }
            System.out.printf(Locale.US, "best B by elements/query = %d (%.1f)   model B*=sqrt(N/2)=%.0f   "
                            + "wide-range model sqrt(0.75N)=%.0f%n",
                    bestB, bestElems, Math.sqrt(N / 2.0), Math.sqrt(0.75 * N));
        }
        write("ext_block_size.csv", csv);
    }

    // ================= Experiment 2: range length =================
    static void rangeLength() throws IOException {
        System.out.println("\n##### EXPERIMENT 2: query range length (query-only trace) #####");
        long[] initial = initialData();
        List<Integer> lengths = new ArrayList<>();
        for (int len = 1; len < N; len *= 2) lengths.add(len);
        lengths.add(N);
        List<String> csv = new ArrayList<>();
        csv.add("range_length,strategy,query_p95_ns,elems_per_query,correct");
        System.out.println("len      | strategy | query p95 ns | elems/query | correct");
        // per strategy (Fenwick, Segment, Sqrt): lists of "beats Naive" per tested length, by time and by elements
        boolean[][] beatsNs = new boolean[3][lengths.size()];
        boolean[][] beatsElems = new boolean[3][lengths.size()];
        for (int li = 0; li < lengths.size(); li++) {
            int len = lengths.get(li);
            List<Operation> trace = fixedLengthQueries(len, 20_000, SEED + len);
            List<Row> rows = runAll(allStrategies(), initial, trace);
            Metrics naiveM = rows.get(0).m();
            for (Row r : rows) {
                System.out.printf(Locale.US, "%-8d | %-8s | %12.0f | %11.1f | %s%n", len, r.strategy(),
                        r.m().queryP95Ns(), r.m().elemsPerQuery(), r.correct() ? "OK" : "MISMATCH");
                csv.add(String.format(Locale.US, "%d,%s,%.1f,%.2f,%b", len, r.strategy(),
                        r.m().queryP95Ns(), r.m().elemsPerQuery(), r.correct()));
            }
            for (int k = 0; k < 3; k++) {
                Metrics m = rows.get(2 + k).m(); // Fenwick, Segment, Sqrt
                beatsNs[k][li] = m.queryP95Ns() < naiveM.queryP95Ns();
                beatsElems[k][li] = m.elemsPerQuery() < naiveM.elemsPerQuery();
            }
        }
        String[] names = {"Fenwick", "Segment", "Sqrt256"};
        System.out.println("\nCrossover vs Naive = smallest tested length from which the strategy beats Naive at EVERY longer tested length:");
        for (int k = 0; k < 3; k++) {
            System.out.printf("  %-8s by time (query p95): %s   by elements touched: %s%n", names[k],
                    stable(beatsNs[k], lengths), stable(beatsElems[k], lengths));
        }
        write("ext_range_length.csv", csv);
    }

    /** Smallest length L such that flags are true for every tested length >= L, or "never". */
    static String stable(boolean[] wins, List<Integer> lengths) {
        int from = -1;
        for (int i = wins.length - 1; i >= 0; i--) {
            if (!wins[i]) break;
            from = lengths.get(i);
        }
        return from < 0 ? "never (within tested lengths)" : String.valueOf(from);
    }

    static List<Operation> fixedLengthQueries(int len, int ops, long seed) {
        Random rnd = new Random(seed);
        List<Operation> trace = new ArrayList<>(ops);
        for (int i = 0; i < ops; i++) {
            int l = 1 + rnd.nextInt(N - len + 1);
            trace.add(Operation.query(l, l + len - 1));
        }
        return trace;
    }

    // ================= Experiment 3: update ratio =================
    static void updateRatio() throws IOException {
        System.out.println("\n##### EXPERIMENT 3: fraction of updates (VARIED ranges, 100,000 operations) #####");
        long[] initial = initialData();
        double[] fractions = {0.00005, 0.0001, 0.0002, 0.0003, 0.0005, 0.001, 0.002, 0.005, 0.01, 0.03,
                0.1, 0.3, 0.5, 0.9};
        List<String> csv = new ArrayList<>();
        csv.add("update_fraction,strategy,mean_ns_per_op,elems_per_op,elems_per_query,elems_per_update,correct");
        System.out.println("update%   | Prefix elems/op | Fenwick elems/op | Prefix ns/op | Fenwick ns/op | cheaper (elems)  | cheaper (ns)");
        double firstElemsFenwickWins = -1, firstNsFenwickWins = -1;
        double qP = 0, uP = 0, qF = 0, uF = 0;
        for (double f : fractions) {
            List<Operation> trace = WorkloadGenerator.generate(N, 100_000, 1.0 - f, 0.0,
                    WorkloadGenerator.RangeMode.VARIED, SEED);
            List<Row> rows = runAll(allStrategies(), initial, trace);
            for (Row r : rows) {
                csv.add(String.format(Locale.US, "%.5f,%s,%.1f,%.2f,%.2f,%.2f,%b", f, r.strategy(),
                        r.m().meanNsPerOp(), r.m().elemsPerOp(), r.m().elemsPerQuery(),
                        r.m().elemsPerUpdate(), r.correct()));
            }
            Metrics p = rows.get(1).m(), fw = rows.get(2).m();
            boolean fwElems = fw.elemsPerOp() < p.elemsPerOp();
            boolean fwNs = fw.meanNsPerOp() < p.meanNsPerOp();
            System.out.printf(Locale.US, "%-9.3f | %15.1f | %16.1f | %12.1f | %13.1f | %-16s | %s%n", f * 100,
                    p.elemsPerOp(), fw.elemsPerOp(), p.meanNsPerOp(), fw.meanNsPerOp(),
                    fwElems ? "Fenwick" : "Prefix", fwNs ? "Fenwick" : "Prefix");
            if (firstElemsFenwickWins < 0 && fwElems) firstElemsFenwickWins = f;
            if (firstNsFenwickWins < 0 && fwNs) firstNsFenwickWins = f;
            if (f == 0.5) { // per-operation costs measured on a balanced trace feed the model
                qP = p.elemsPerQuery(); uP = p.elemsPerUpdate();
                qF = fw.elemsPerQuery(); uF = fw.elemsPerUpdate();
            }
        }
        // cost(f) = (1-f)*q + f*u ; equal when f* = (qF - qP) / ((qF - qP) + (uP - uF))
        double model = (qF - qP) / ((qF - qP) + (uP - uF));
        System.out.printf(Locale.US,
                "%nModel from measured costs (Prefix q=%.1f u=%.1f ; Fenwick q=%.1f u=%.1f): break-even f* = %.4f%%%n",
                qP, uP, qF, uF, model * 100);
        System.out.printf(Locale.US, "Measured: Fenwick first cheaper at update fraction >= %s (elements/op), %s (ns/op)%n",
                pct(firstElemsFenwickWins), pct(firstNsFenwickWins));
        write("ext_update_ratio.csv", csv);
    }

    static String pct(double f) {
        return f < 0 ? "never in the tested grid" : String.format(Locale.US, "%.3f%%", f * 100);
    }

    // ================= Experiment 4: update position =================
    enum Position { HEAD, TAIL, UNIFORM, HOT }

    static void updatePosition() throws IOException {
        System.out.println("\n##### EXPERIMENT 4: where the updates land (50% queries VARIED, 50% updates) #####");
        long[] initial = initialData();
        List<String> csv = new ArrayList<>();
        csv.add("update_position,strategy,update_p95_ns,elems_per_update,query_p95_ns,elems_per_query,correct");
        System.out.println("position | strategy | update p95 ns | elems/update | query p95 ns | elems/query | correct");
        for (Position pos : Position.values()) {
            List<Operation> trace = positionTrace(pos, 50_000, SEED + pos.ordinal());
            for (Row r : runAll(allStrategies(), initial, trace)) {
                System.out.printf(Locale.US, "%-8s | %-8s | %13.0f | %12.1f | %12.0f | %11.1f | %s%n", pos,
                        r.strategy(), r.m().updateP95Ns(), r.m().elemsPerUpdate(), r.m().queryP95Ns(),
                        r.m().elemsPerQuery(), r.correct() ? "OK" : "MISMATCH");
                csv.add(String.format(Locale.US, "%s,%s,%.1f,%.2f,%.1f,%.2f,%b", pos, r.strategy(),
                        r.m().updateP95Ns(), r.m().elemsPerUpdate(), r.m().queryP95Ns(),
                        r.m().elemsPerQuery(), r.correct()));
            }
        }
        write("ext_update_position.csv", csv);
    }

    static List<Operation> positionTrace(Position pos, int ops, long seed) {
        Random rnd = new Random(seed);
        int[] hot = new int[100];
        for (int i = 0; i < hot.length; i++) hot[i] = 1 + rnd.nextInt(N);
        List<Operation> trace = new ArrayList<>(ops);
        for (int i = 0; i < ops; i++) {
            if (rnd.nextBoolean()) {
                int len = switch (rnd.nextInt(3)) {
                    case 0 -> 1 + rnd.nextInt(WorkloadGenerator.SHORT_MAX_LEN);
                    case 1 -> 1 + rnd.nextInt(N / 10);
                    default -> N / 2 + rnd.nextInt(N / 2 + 1);
                };
                int l = 1 + rnd.nextInt(N - len + 1);
                trace.add(Operation.query(l, l + len - 1));
            } else {
                int day = switch (pos) {
                    case HEAD -> 1 + rnd.nextInt(100);
                    case TAIL -> N - rnd.nextInt(100);
                    case UNIFORM -> 1 + rnd.nextInt(N);
                    default -> rnd.nextDouble() < 0.9 ? hot[rnd.nextInt(hot.length)] : 1 + rnd.nextInt(N);
                };
                trace.add(Operation.update(day, DatasetGenerator.randomValue(rnd)));
            }
        }
        return trace;
    }

    // ================= output =================
    static void write(String file, List<String> lines) throws IOException {
        Path out = Path.of("data", file);
        Files.createDirectories(out.getParent());
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(out))) {
            for (String line : lines) w.println(line);
        }
        System.out.println("Saved " + out);
    }

    public static void main(String[] args) throws IOException {
        String which = args.length == 0 ? "all" : args[0];
        switch (which) {
            case "blocksize":   blockSize(); break;
            case "rangelen":    rangeLength(); break;
            case "updateratio": updateRatio(); break;
            case "updatepos":   updatePosition(); break;
            case "all":
                blockSize();
                rangeLength();
                updateRatio();
                updatePosition();
                break;
            default:
                System.out.println("usage: BenchmarkExtensions [all|blocksize|rangelen|updateratio|updatepos]");
        }
    }
}
