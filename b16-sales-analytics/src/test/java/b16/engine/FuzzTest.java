package b16.engine;

import static org.junit.jupiter.api.Assertions.*;

import b16.bench.Operation;
import b16.bench.WorkloadGenerator;
import b16.bench.WorkloadGenerator.RangeMode;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Fuzz test: 10.000 thao tác ngẫu nhiên, mọi chiến lược phải khớp NaiveScan (0 mismatch)
 * cho cả query lẫn tổng toàn bộ sau cùng.
 */
class FuzzTest {
    private static final int OPS = 10_000;

    private static void apply(SalesIndex idx, Operation op, long[] out, int i) {
        switch (op.type()) {
            case QUERY -> out[i] = idx.rangeSum(op.a(), op.b());
            case UPDATE -> idx.update(op.a(), op.value());
            case APPEND -> idx.append(op.value());
        }
    }

    private static void runFuzz(int initialSize, RangeMode mode, long seed) {
        long[] data = b16.bench.DatasetGenerator.generate(initialSize, seed);
        List<Operation> ops = WorkloadGenerator.mixed(initialSize, OPS, mode, seed + 1);

        SalesIndex ref = new NaiveScan();
        ref.build(data);
        long[] expected = new long[OPS];
        for (int i = 0; i < OPS; i++) {
            apply(ref, ops.get(i), expected, i);
        }

        for (var factory : Strategies.list()) {
            SalesIndex idx = factory.get();
            idx.build(data);
            long[] actual = new long[OPS];
            int mismatches = 0;
            for (int i = 0; i < OPS; i++) {
                apply(idx, ops.get(i), actual, i);
                if (ops.get(i).type() == Operation.Type.QUERY && actual[i] != expected[i]) {
                    mismatches++;
                }
            }
            assertEquals(0, mismatches, idx.name() + " mismatches (N=" + initialSize + ", " + mode + ")");
            assertEquals(ref.size(), idx.size());
            assertEquals(ref.rangeSum(1, ref.size()), idx.rangeSum(1, idx.size()),
                    idx.name() + " total differs");
        }
    }

    @Test void tiny()   { for (RangeMode m : RangeMode.values()) runFuzz(5, m, 1); }
    @Test void medium() { for (RangeMode m : RangeMode.values()) runFuzz(1_000, m, 2); }
    @Test void large()  { for (RangeMode m : RangeMode.values()) runFuzz(100_000, m, 3); }
}
