package b16.bench;

import b16.engine.FenwickTree;
import b16.engine.NaiveScan;
import b16.engine.PrefixSum;
import b16.engine.SalesIndex;
import b16.engine.SegmentTree;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Benchmark B16: 100,000 slots, 100,000 operations per workload.
 *
 * METHOD (copy into the report):
 *  - Every strategy replays exactly the same trace (WorkloadGenerator, fixed seed).
 *  - The trace is cut into windows of BATCH operations. Inside a window the operations run
 *    in the order APPEND, QUERY, UPDATE (the same order for every strategy), so that all
 *    queries of a window can be timed together and all updates of a window together.
 *  - Latency sample = time of the group / number of ops in the group (ns per op),
 *    measured with System.nanoTime() around the whole group. p95 is taken over the samples
 *    of query groups and of update groups separately.
 *  - WARMUP_OPS operations run first on a throwaway instance so the JIT has compiled the code.
 *  - Elements touched (OpStats.elementsTouched) are summed in a separate untimed pass, so
 *    reading the stats never disturbs the timings.
 *  - Correctness: the sum of all query answers (checksum) and the final size must equal
 *    those of NaiveScan, which is the reference.
 *  - Memory: OpStats.indexMemoryBytes = length * 8 + 16 per long[] (exact, not a JVM estimate).
 *  - The engine keeps its own stats (it calls nanoTime itself); that overhead is the same
 *    for all four strategies.
 */
public final class BenchmarkRunner {

    static final int N = 100_000;
    static final int OPS = 100_000;
    static final int BATCH = 250;
    static final int WARMUP_OPS = 5_000;
    static final long SEED = 20261211L;

    static final String[] STRATEGIES = {"Naive", "Prefix", "Fenwick", "Segment"}; // Naive first = reference

    /** Index capacity. BenchmarkBySize changes it so that it matches each input size N. */
    static int capacity = DatasetGenerator.CAPACITY;

    /** >>> The only place that depends on the engine constructors. Adjust if they differ. <<< */
    static SalesIndex create(String name) {
        int cap = capacity;
        switch (name) {
            case "Naive":   return new NaiveScan(cap);
            case "Prefix":  return new PrefixSum(cap);
            case "Fenwick": return new FenwickTree(cap);
            case "Segment": return new SegmentTree(cap);
            default: throw new IllegalArgumentException("Unknown strategy " + name);
        }
    }

    interface Gen {
        List<Operation> make(int n, int ops, WorkloadGenerator.RangeMode mode, long seed);
    }

    record Window(Operation[] appends, Operation[] queries, Operation[] updates) { }

    record Result(String strategy, String workload, WorkloadGenerator.RangeMode mode,
                  double queryP95Ns, double updateP95Ns,
                  double elemsPerQuery, double elemsPerUpdate,
                  long memoryBytes, boolean correct) { }

    static volatile long sink; // keeps the JIT from removing the timed loops

    public static void main(String[] args) throws IOException {
        long[] initial = new long[N];
        Random dr = new Random(SEED);
        for (int i = 0; i < N; i++) initial[i] = DatasetGenerator.randomValue(dr);

        String[] workloadNames = {"READ_HEAVY", "UPDATE_HEAVY", "MIXED"};
        Gen[] gens = {WorkloadGenerator::readHeavy, WorkloadGenerator::updateHeavy, WorkloadGenerator::mixed};
        WorkloadGenerator.RangeMode[] modes = {WorkloadGenerator.RangeMode.SHORT, WorkloadGenerator.RangeMode.WIDE};

        List<Result> all = new ArrayList<>();
        for (int w = 0; w < gens.length; w++) {
            for (WorkloadGenerator.RangeMode mode : modes) {
                List<Operation> trace = gens[w].make(N, OPS, mode, SEED);
                List<Window> windows = toWindows(trace);
                System.out.printf("%n== %s, %s: %d queries, %d updates, %d appends ==%n",
                        workloadNames[w], mode,
                        WorkloadGenerator.count(trace, Operation.Type.QUERY),
                        WorkloadGenerator.count(trace, Operation.Type.UPDATE),
                        WorkloadGenerator.count(trace, Operation.Type.APPEND));

                long refChecksum = 0;
                int refSize = 0;
                for (String s : STRATEGIES) {
                    warmUp(s, initial, windows);
                    System.gc();
                    long[] outChecksumAndSize = new long[2];
                    Result r = run(s, workloadNames[w], mode, initial, windows, outChecksumAndSize,
                            refChecksum, refSize);
                    if (s.equals("Naive")) {
                        refChecksum = outChecksumAndSize[0];
                        refSize = (int) outChecksumAndSize[1];
                        r = new Result(r.strategy(), r.workload(), r.mode(), r.queryP95Ns(), r.updateP95Ns(),
                                r.elemsPerQuery(), r.elemsPerUpdate(), r.memoryBytes(), true);
                    }
                    all.add(r);
                    print(r);
                }
            }
        }

        Path out = Path.of("data", "benchmark_results.csv");
        Files.createDirectories(out.getParent());
        writeCsv(all, out);
        System.out.println("\nSaved " + out);
    }

    // ---------- trace -> windows (APPEND, QUERY, UPDATE inside each window) ----------
    static List<Window> toWindows(List<Operation> trace) {
        List<Window> windows = new ArrayList<>();
        for (int from = 0; from < trace.size(); from += BATCH) {
            int to = Math.min(trace.size(), from + BATCH);
            List<Operation> ap = new ArrayList<>(), qu = new ArrayList<>(), up = new ArrayList<>();
            for (int i = from; i < to; i++) {
                Operation op = trace.get(i);
                switch (op.type()) {
                    case APPEND: ap.add(op); break;
                    case QUERY:  qu.add(op); break;
                    default:     up.add(op); break;
                }
            }
            windows.add(new Window(ap.toArray(new Operation[0]),
                    qu.toArray(new Operation[0]), up.toArray(new Operation[0])));
        }
        return windows;
    }

    // ---------- warm-up ----------
    static void warmUp(String strategy, long[] initial, List<Window> windows) {
        SalesIndex idx = create(strategy);
        idx.build(initial.clone());
        int done = 0;
        long acc = 0;
        for (Window w : windows) {
            for (Operation op : w.appends()) { idx.append(op.value()); done++; }
            for (Operation op : w.queries()) { acc += idx.rangeSum(op.a(), op.b()); done++; }
            for (Operation op : w.updates()) { idx.update(op.a(), op.value()); done++; }
            if (done >= WARMUP_OPS) break;
        }
        sink = acc;
    }

    // ---------- one strategy, one trace ----------
    static Result run(String strategy, String workload, WorkloadGenerator.RangeMode mode,
                      long[] initial, List<Window> windows, long[] out,
                      long refChecksum, int refSize) {

        // Pass A: untimed. Correctness checksum + elements touched.
        SalesIndex idx = create(strategy);
        idx.build(initial.clone());
        long memAfterBuild = idx.getStats().indexMemoryBytes;
        long checksum = 0, touchedQ = 0, touchedU = 0, nQ = 0, nU = 0;
        for (Window w : windows) {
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
        out[0] = checksum;
        out[1] = finalSize;

        // Pass B: timed, no stats reads inside the timed region.
        idx = create(strategy);
        idx.build(initial.clone());
        List<Double> qSamples = new ArrayList<>(), uSamples = new ArrayList<>();
        long acc = 0;
        for (Window w : windows) {
            for (Operation op : w.appends()) idx.append(op.value());

            Operation[] qs = w.queries();
            if (qs.length > 0) {
                long t0 = System.nanoTime();
                for (Operation op : qs) acc += idx.rangeSum(op.a(), op.b());
                qSamples.add((System.nanoTime() - t0) / (double) qs.length);
            }
            Operation[] us = w.updates();
            if (us.length > 0) {
                long t0 = System.nanoTime();
                for (Operation op : us) idx.update(op.a(), op.value());
                uSamples.add((System.nanoTime() - t0) / (double) us.length);
            }
        }
        sink = acc;

        boolean correct = strategy.equals("Naive") || (checksum == refChecksum && finalSize == refSize);
        return new Result(strategy, workload, mode,
                p95(qSamples), p95(uSamples),
                nQ == 0 ? 0 : touchedQ / (double) nQ,
                nU == 0 ? 0 : touchedU / (double) nU,
                memory, correct);
    }

    static double p95(List<Double> samples) {
        if (samples.isEmpty()) return 0;
        double[] a = samples.stream().mapToDouble(Double::doubleValue).toArray();
        Arrays.sort(a);
        return a[(int) Math.ceil(0.95 * a.length) - 1];
    }

    // ---------- output ----------
    static void print(Result r) {
        System.out.printf(Locale.US,
                "%-8s | query p95 %10.0f ns | update p95 %10.0f ns | elems/query %10.1f | elems/update %10.1f | mem %9d B | %s%n",
                r.strategy(), r.queryP95Ns(), r.updateP95Ns(), r.elemsPerQuery(), r.elemsPerUpdate(),
                r.memoryBytes(), r.correct() ? "OK" : "MISMATCH");
    }

    static void writeCsv(List<Result> rs, Path file) throws IOException {
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(file))) {
            w.println("strategy,workload,range,query_p95_ns,update_p95_ns,elems_per_query,elems_per_update,memory_bytes,correct");
            for (Result r : rs) {
                w.printf(Locale.US, "%s,%s,%s,%.1f,%.1f,%.2f,%.2f,%d,%b%n",
                        r.strategy(), r.workload(), r.mode(), r.queryP95Ns(), r.updateP95Ns(),
                        r.elemsPerQuery(), r.elemsPerUpdate(), r.memoryBytes(), r.correct());
            }
        }
    }
}