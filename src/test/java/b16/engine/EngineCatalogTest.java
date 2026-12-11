package b16.engine;

import static org.junit.jupiter.api.Assertions.*;

import b16.bench.DatasetGenerator;
import java.util.function.IntFunction;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Ví dụ trong catalog B16 (p.72) và các hành vi cơ bản, chạy trên cả 4 chiến lược. */
class EngineCatalogTest {

    private static final String SRC = "b16.engine.EngineFactories#engines";

    private static SalesIndex catalogIndex(IntFunction<SalesIndex> f) {
        SalesIndex idx = f.apply(AbstractSalesIndex.DEFAULT_CAPACITY);
        idx.build(DatasetGenerator.catalogExample()); // [5, 2, 7, 3, 4]
        return idx;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void catalogExample(String name, IntFunction<SalesIndex> f) {
        SalesIndex idx = catalogIndex(f);
        assertEquals(5, idx.size());
        assertEquals(12L, idx.rangeSum(2, 4));   // 2 + 7 + 3
        idx.update(3, 10);                       // ngày 3: 7 -> 10
        assertEquals(15L, idx.rangeSum(2, 4));   // 2 + 10 + 3
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void singleDayAndFullRange(String name, IntFunction<SalesIndex> f) {
        SalesIndex idx = catalogIndex(f);
        assertEquals(5L, idx.rangeSum(1, 1));
        assertEquals(7L, idx.rangeSum(3, 3));
        assertEquals(4L, idx.rangeSum(5, 5));
        assertEquals(21L, idx.rangeSum(1, 5));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void appendAddsDayAtTheEnd(String name, IntFunction<SalesIndex> f) {
        SalesIndex idx = catalogIndex(f);
        idx.append(6);
        assertEquals(6, idx.size());
        assertEquals(6L, idx.rangeSum(6, 6));
        assertEquals(27L, idx.rangeSum(1, 6));
        idx.update(6, 100);
        assertEquals(100L, idx.rangeSum(6, 6));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void buildAgainResetsEverything(String name, IntFunction<SalesIndex> f) {
        SalesIndex idx = catalogIndex(f);
        idx.update(1, 1000);
        idx.append(9);
        idx.build(DatasetGenerator.catalogExample());
        assertEquals(5, idx.size());
        assertEquals(21L, idx.rangeSum(1, 5));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void statsAreRecordedForTheLastOperation(String name, IntFunction<SalesIndex> f) {
        SalesIndex idx = catalogIndex(f);
        assertEquals("build", idx.getStats().lastOperation);

        idx.rangeSum(2, 4);
        assertEquals("rangeSum", idx.getStats().lastOperation);
        assertTrue(idx.getStats().elementsTouched >= 0);
        assertTrue(idx.getStats().lastLatencyNanos >= 0);
        assertTrue(idx.getStats().indexMemoryBytes > 0);

        idx.update(3, 10);
        assertEquals("update", idx.getStats().lastOperation);

        idx.append(1);
        assertEquals("append", idx.getStats().lastOperation);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void nameIsNotEmpty(String name, IntFunction<SalesIndex> f) {
        String n = f.apply(10).name();
        assertNotNull(n);
        assertFalse(n.isBlank());
    }
}
