package b16.engine;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Acceptance test của catalog p.72 (1-based): [5,2,7,3,4]. */
class CatalogExampleTest {

    @ParameterizedTest
    @MethodSource("b16.engine.Strategies#all")
    void catalogExample(Supplier<SalesIndex> factory) {
        SalesIndex idx = factory.get();
        idx.build(new long[] {5, 2, 7, 3, 4});
        assertEquals(12, idx.rangeSum(2, 4));
        assertEquals(3 , 4 - 2 + 1); // số ngày bao phủ
        idx.update(3, 10);
        assertEquals(15, idx.rangeSum(2, 4));
    }

    @ParameterizedTest
    @MethodSource("b16.engine.Strategies#all")
    void appendThenQuery(Supplier<SalesIndex> factory) {
        SalesIndex idx = factory.get();
        idx.build(new long[] {5, 2, 7, 3, 4});
        idx.append(6);
        assertEquals(6, idx.size());
        assertEquals(6, idx.rangeSum(6, 6));
        assertEquals(27, idx.rangeSum(1, 6));
        idx.update(6, 1);
        assertEquals(22, idx.rangeSum(1, 6));
    }

    @ParameterizedTest
    @MethodSource("b16.engine.Strategies#all")
    void singleDayAndFullRange(Supplier<SalesIndex> factory) {
        SalesIndex idx = factory.get();
        idx.build(new long[] {5, 2, 7, 3, 4});
        assertEquals(5, idx.rangeSum(1, 1));
        assertEquals(4, idx.rangeSum(5, 5));
        assertEquals(21, idx.rangeSum(1, 5));
    }

    @ParameterizedTest
    @MethodSource("b16.engine.Strategies#all")
    void rebuildResetsData(Supplier<SalesIndex> factory) {
        SalesIndex idx = factory.get();
        idx.build(new long[] {9, 9, 9, 9, 9, 9});
        idx.build(new long[] {1, 2});
        assertEquals(2, idx.size());
        assertEquals(3, idx.rangeSum(1, 2));
        idx.append(4);
        assertEquals(7, idx.rangeSum(1, 3));
    }
}
