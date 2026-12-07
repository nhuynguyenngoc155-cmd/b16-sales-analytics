package b16.engine;

import static org.junit.jupiter.api.Assertions.*;

import b16.bench.DatasetGenerator;
import java.util.function.IntFunction;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Input sai => IllegalArgumentException; append khi đầy => IllegalStateException.
 * Sau một thao tác bị từ chối, dữ liệu phải còn nguyên.
 */
class EngineValidationTest {

    private static final String SRC = "b16.engine.EngineFactories#engines";

    private static SalesIndex catalogIndex(IntFunction<SalesIndex> f) {
        SalesIndex idx = f.apply(AbstractSalesIndex.DEFAULT_CAPACITY);
        idx.build(DatasetGenerator.catalogExample());
        return idx;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void invalidRangesAreRejected(String name, IntFunction<SalesIndex> f) {
        SalesIndex idx = catalogIndex(f);
        assertThrows(IllegalArgumentException.class, () -> idx.rangeSum(4, 2));  // L > R
        assertThrows(IllegalArgumentException.class, () -> idx.rangeSum(0, 3));  // L < 1
        assertThrows(IllegalArgumentException.class, () -> idx.rangeSum(1, 6));  // R > size
        assertThrows(IllegalArgumentException.class, () -> idx.rangeSum(-1, 2));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void invalidUpdatesAreRejected(String name, IntFunction<SalesIndex> f) {
        SalesIndex idx = catalogIndex(f);
        assertThrows(IllegalArgumentException.class, () -> idx.update(0, 1));
        assertThrows(IllegalArgumentException.class, () -> idx.update(6, 1));
        assertThrows(IllegalArgumentException.class, () -> idx.update(1, -1)); // giá trị âm
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void negativeAppendIsRejected(String name, IntFunction<SalesIndex> f) {
        SalesIndex idx = catalogIndex(f);
        assertThrows(IllegalArgumentException.class, () -> idx.append(-5));
        assertEquals(5, idx.size());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void invalidBuildIsRejected(String name, IntFunction<SalesIndex> f) {
        SalesIndex idx = f.apply(10);
        assertThrows(IllegalArgumentException.class, () -> idx.build(null));
        assertThrows(IllegalArgumentException.class, () -> idx.build(new long[0]));
        assertThrows(IllegalArgumentException.class, () -> idx.build(new long[11])); // vượt dung lượng
        assertThrows(IllegalArgumentException.class, () -> idx.build(new long[] {1, -2, 3}));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void failedOperationsLeaveDataUntouched(String name, IntFunction<SalesIndex> f) {
        SalesIndex idx = catalogIndex(f);
        assertThrows(IllegalArgumentException.class, () -> idx.update(1, -1));
        assertThrows(IllegalArgumentException.class, () -> idx.update(99, 1));
        assertThrows(IllegalArgumentException.class, () -> idx.append(-1));
        assertEquals(5, idx.size());
        assertEquals(21L, idx.rangeSum(1, 5));
        assertEquals(5L, idx.rangeSum(1, 1));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void appendWhenFullThrowsIllegalState(String name, IntFunction<SalesIndex> f) {
        SalesIndex idx = f.apply(5);
        idx.build(DatasetGenerator.catalogExample()); // đã đầy: 5/5
        assertEquals(5, idx.capacity());
        assertThrows(IllegalStateException.class, () -> idx.append(1));
        assertEquals(5, idx.size());
        assertEquals(21L, idx.rangeSum(1, 5));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void canFillUpToFullCapacityAndNotBeyond(String name, IntFunction<SalesIndex> f) {
        int cap = AbstractSalesIndex.DEFAULT_CAPACITY;
        long[] data = DatasetGenerator.generate(cap - 3, 21);
        SalesIndex idx = f.apply(cap);
        idx.build(data);
        idx.append(10);
        idx.append(20);
        idx.append(30);
        assertEquals(cap, idx.size());

        long expected = 0;
        for (long v : data) {
            expected += v;
        }
        expected += 60;
        assertEquals(expected, idx.rangeSum(1, cap));
        assertThrows(IllegalStateException.class, () -> idx.append(40));
    }
}
