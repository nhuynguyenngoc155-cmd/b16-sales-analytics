package b16.bench;

import static org.junit.jupiter.api.Assertions.*;

import b16.bench.WorkloadGenerator.RangeMode;
import java.util.List;
import org.junit.jupiter.api.Test;

class WorkloadGeneratorTest {

    private static final int N = 100_000;
    private static final int OPS = 100_000;

    @Test
    void sameSeedGivesSameTrace() {
        assertEquals(WorkloadGenerator.mixed(1_000, 5_000, RangeMode.VARIED, 3),
                WorkloadGenerator.mixed(1_000, 5_000, RangeMode.VARIED, 3));
    }

    @Test
    void producesRequestedNumberOfOps() {
        assertEquals(OPS, WorkloadGenerator.readHeavy(N, OPS, RangeMode.VARIED, 1).size());
        assertEquals(0, WorkloadGenerator.readHeavy(N, 0, RangeMode.VARIED, 1).size());
    }

    @Test
    void readHeavyIsMostlyQueries() {
        List<Operation> ops = WorkloadGenerator.readHeavy(N, OPS, RangeMode.VARIED, 1);
        double q = WorkloadGenerator.count(ops, Operation.Type.QUERY) / (double) OPS;
        assertEquals(0.90, q, 0.01);
    }

    @Test
    void updateHeavyIsMostlyUpdates() {
        List<Operation> ops = WorkloadGenerator.updateHeavy(N, OPS, RangeMode.VARIED, 1);
        double u = WorkloadGenerator.count(ops, Operation.Type.UPDATE) / (double) OPS;
        double q = WorkloadGenerator.count(ops, Operation.Type.QUERY) / (double) OPS;
        assertEquals(0.89, u, 0.01);
        assertEquals(0.10, q, 0.01);
    }

    @Test
    void mixedIsRoughlyHalfAndHalf() {
        List<Operation> ops = WorkloadGenerator.mixed(N, OPS, RangeMode.VARIED, 1);
        double q = WorkloadGenerator.count(ops, Operation.Type.QUERY) / (double) OPS;
        assertEquals(0.50, q, 0.01);
    }

    /** Mô phỏng kích thước dữ liệu và kiểm tra mọi thao tác đều hợp lệ lúc xảy ra. */
    @Test
    void everyOperationIsValidWhenItHappens() {
        for (RangeMode mode : RangeMode.values()) {
            for (int initial : new int[] {5, 1_000, N}) {
                int size = initial;
                for (Operation op : WorkloadGenerator.mixed(initial, 20_000, mode, 11)) {
                    switch (op.type()) {
                        case QUERY:
                            assertTrue(op.a() >= 1 && op.a() <= op.b() && op.b() <= size,
                                    "bad query " + op + " at size " + size);
                            break;
                        case UPDATE:
                            assertTrue(op.a() >= 1 && op.a() <= size,
                                    "bad update " + op + " at size " + size);
                            break;
                        default:
                            size++;
                            break;
                    }
                    assertTrue(size <= DatasetGenerator.CAPACITY);
                }
            }
        }
    }

    @Test
    void shortRangesAreShort() {
        for (Operation op : WorkloadGenerator.generate(N, 20_000, 1.0, 0.0, RangeMode.SHORT, 5)) {
            assertTrue(op.b() - op.a() + 1 <= WorkloadGenerator.SHORT_MAX_LEN);
        }
    }

    @Test
    void wideRangesCoverAtLeastHalf() {
        for (Operation op : WorkloadGenerator.generate(N, 20_000, 1.0, 0.0, RangeMode.WIDE, 5)) {
            assertTrue(op.b() - op.a() + 1 >= N / 2);
        }
    }

    @Test
    void neverAppendsBeyondCapacity() {
        List<Operation> ops = WorkloadGenerator.generate(DatasetGenerator.CAPACITY, 5_000,
                0.0, 0.5, RangeMode.SHORT, 9);
        assertEquals(0, WorkloadGenerator.count(ops, Operation.Type.APPEND));
        assertEquals(5_000, WorkloadGenerator.count(ops, Operation.Type.UPDATE));
    }

    @Test
    void tinyDatasetWorks() {
        // ví dụ catalog: N = 5 vẫn sinh được query hợp lệ
        for (Operation op : WorkloadGenerator.generate(5, 1_000, 1.0, 0.0, RangeMode.VARIED, 2)) {
            assertTrue(op.a() >= 1 && op.a() <= op.b() && op.b() <= 5);
        }
    }

    @Test
    void invalidArgumentsAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> WorkloadGenerator.generate(0, 10, 0.5, 0.0, RangeMode.SHORT, 1));
        assertThrows(IllegalArgumentException.class,
                () -> WorkloadGenerator.generate(10, -1, 0.5, 0.0, RangeMode.SHORT, 1));
        assertThrows(IllegalArgumentException.class,
                () -> WorkloadGenerator.generate(10, 10, 0.8, 0.5, RangeMode.SHORT, 1));
        assertThrows(IllegalArgumentException.class,
                () -> WorkloadGenerator.generate(10, 10, 0.5, 0.0, null, 1));
    }
}
