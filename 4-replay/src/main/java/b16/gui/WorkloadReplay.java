package b16.gui;

import b16.bench.Operation;
import b16.engine.IndexFactory;
import b16.engine.SalesIndex;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Replays one workload trace on all four strategies, the same way as BenchmarkRunner:
 * windows of 250 operations, run as APPEND, QUERY, UPDATE groups; latency sample = group time /
 * group size; p95 over the samples. A separate untimed pass counts elements touched and checks
 * every strategy against NaiveScan (checksum of all query answers + final size).
 */
final class WorkloadReplay {
    static final int BATCH = 250;
    static final int WARMUP_OPS = 5_000;

    record Result(String workload, IndexFactory.Type strategy, int days, int ops, String range,
                  double queryP95Ns, double updateP95Ns, double elemsPerQuery, double elemsPerUpdate,
                  long memoryBytes, boolean correct) { }

    interface Progress {
        void report(int percent, String stage);
    }

    private record Window(Operation[] appends, Operation[] queries, Operation[] updates) { }

    private static volatile long sink;

    private WorkloadReplay() { }

    static int capacityFor(int days, int ops) {
        int p = 1;
        while (p < days + ops / 50 + 16) {
            p <<= 1;
        }
        return p;
    }

    static List<Result> run(String workload, String range, long[] initial, List<Operation> trace,
                            Progress progress, BooleanSupplier cancelled) {
        int capacity = capacityFor(initial.length, trace.size());
        List<Window> windows = toWindows(trace);
        IndexFactory.Type[] types = IndexFactory.Type.values();
        int totalSteps = types.length * windows.size() * 2;
        int step = 0;

        List<Result> results = new ArrayList<>();
        long refChecksum = 0;
        int refSize = 0;
        for (IndexFactory.Type type : types) {
            if (cancelled.getAsBoolean()) {
                return null;
            }
            progress.report(step * 100 / totalSteps, type.displayName() + ": warm-up");
            warmUp(type, capacity, initial, windows);

            SalesIndex idx = IndexFactory.create(type, capacity);
            idx.build(initial.clone());
            long memory = idx.getStats().indexMemoryBytes;
            long checksum = 0, touchedQ = 0, touchedU = 0, nQ = 0, nU = 0;
            for (Window w : windows) {
                for (Operation op : w.appends()) {
                    idx.append(op.value());
                }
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
                if (++step % 20 == 0) {
                    if (cancelled.getAsBoolean()) {
                        return null;
                    }
                    progress.report(step * 100 / totalSteps, type.displayName() + ": counting elements");
                }
            }
            int finalSize = idx.size();

            idx = IndexFactory.create(type, capacity);
            idx.build(initial.clone());
            List<Double> qs = new ArrayList<>(), us = new ArrayList<>();
            long acc = 0;
            for (Window w : windows) {
                for (Operation op : w.appends()) {
                    idx.append(op.value());
                }
                if (w.queries().length > 0) {
                    long t0 = System.nanoTime();
                    for (Operation op : w.queries()) {
                        acc += idx.rangeSum(op.a(), op.b());
                    }
                    qs.add((System.nanoTime() - t0) / (double) w.queries().length);
                }
                if (w.updates().length > 0) {
                    long t0 = System.nanoTime();
                    for (Operation op : w.updates()) {
                        idx.update(op.a(), op.value());
                    }
                    us.add((System.nanoTime() - t0) / (double) w.updates().length);
                }
                if (++step % 20 == 0) {
                    if (cancelled.getAsBoolean()) {
                        return null;
                    }
                    progress.report(step * 100 / totalSteps, type.displayName() + ": timed run");
                }
            }
            sink = acc;

            if (type == IndexFactory.Type.NAIVE) {
                refChecksum = checksum;
                refSize = finalSize;
            }
            boolean correct = checksum == refChecksum && finalSize == refSize;
            results.add(new Result(workload, type, initial.length, trace.size(), range,
                    p95(qs), p95(us),
                    nQ == 0 ? 0 : touchedQ / (double) nQ,
                    nU == 0 ? 0 : touchedU / (double) nU,
                    memory, correct));
        }
        progress.report(100, "done");
        return results;
    }

    private static void warmUp(IndexFactory.Type type, int capacity, long[] initial, List<Window> windows) {
        SalesIndex idx = IndexFactory.create(type, capacity);
        idx.build(initial.clone());
        int done = 0;
        long acc = 0;
        for (Window w : windows) {
            for (Operation op : w.appends()) {
                idx.append(op.value());
                done++;
            }
            for (Operation op : w.queries()) {
                acc += idx.rangeSum(op.a(), op.b());
                done++;
            }
            for (Operation op : w.updates()) {
                idx.update(op.a(), op.value());
                done++;
            }
            if (done >= WARMUP_OPS) {
                break;
            }
        }
        sink = acc;
    }

    private static List<Window> toWindows(List<Operation> trace) {
        List<Window> windows = new ArrayList<>();
        for (int from = 0; from < trace.size(); from += BATCH) {
            int to = Math.min(trace.size(), from + BATCH);
            List<Operation> ap = new ArrayList<>(), qu = new ArrayList<>(), up = new ArrayList<>();
            for (int i = from; i < to; i++) {
                Operation op = trace.get(i);
                switch (op.type()) {
                    case APPEND: ap.add(op); break;
                    case QUERY: qu.add(op); break;
                    default: up.add(op); break;
                }
            }
            windows.add(new Window(ap.toArray(new Operation[0]), qu.toArray(new Operation[0]),
                    up.toArray(new Operation[0])));
        }
        return windows;
    }

    static double p95(List<Double> samples) {
        if (samples.isEmpty()) {
            return 0;
        }
        double[] a = samples.stream().mapToDouble(Double::doubleValue).toArray();
        Arrays.sort(a);
        return a[(int) Math.ceil(0.95 * a.length) - 1];
    }
}
