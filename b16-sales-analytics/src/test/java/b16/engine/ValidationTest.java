package b16.engine;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ValidationTest {

    private static SalesIndex built(Supplier<SalesIndex> f) {
        SalesIndex idx = f.get();
        idx.build(new long[] {5, 2, 7, 3, 4});
        return idx;
    }

    @ParameterizedTest
    @MethodSource("b16.engine.Strategies#all")
    void lGreaterThanRIsRejected(Supplier<SalesIndex> f) {
        IllegalArgumentException e =
                assertThrows(IllegalArgumentException.class, () -> built(f).rangeSum(4, 2));
        assertTrue(e.getMessage().contains("must be <="));
    }

    @ParameterizedTest
    @MethodSource("b16.engine.Strategies#all")
    void dayOutOfRangeIsRejected(Supplier<SalesIndex> f) {
        SalesIndex idx = built(f);
        assertThrows(IllegalArgumentException.class, () -> idx.rangeSum(0, 3));
        assertThrows(IllegalArgumentException.class, () -> idx.rangeSum(1, 6));
        assertThrows(IllegalArgumentException.class, () -> idx.update(0, 1));
        assertThrows(IllegalArgumentException.class, () -> idx.update(6, 1));
    }

    @ParameterizedTest
    @MethodSource("b16.engine.Strategies#all")
    void negativeValueIsRejected(Supplier<SalesIndex> f) {
        SalesIndex idx = built(f);
        assertThrows(IllegalArgumentException.class, () -> idx.update(1, -1));
        assertThrows(IllegalArgumentException.class, () -> idx.append(-5));
        assertThrows(IllegalArgumentException.class, () -> f.get().build(new long[] {1, -2}));
    }

    @ParameterizedTest
    @MethodSource("b16.engine.Strategies#all")
    void badBuildInputIsRejected(Supplier<SalesIndex> f) {
        SalesIndex idx = f.get();
        assertThrows(IllegalArgumentException.class, () -> idx.build(null));
        assertThrows(IllegalArgumentException.class, () -> idx.build(new long[0]));
        assertThrows(IllegalArgumentException.class, () -> idx.build(new long[idx.capacity() + 1]));
    }

    @ParameterizedTest
    @MethodSource("b16.engine.Strategies#all")
    void invalidCallLeavesDataUntouched(Supplier<SalesIndex> f) {
        SalesIndex idx = built(f);
        assertThrows(IllegalArgumentException.class, () -> idx.update(2, -9));
        assertThrows(IllegalArgumentException.class, () -> idx.update(9, 1));
        assertEquals(21, idx.rangeSum(1, 5));
        assertEquals(5, idx.size());
    }

    @ParameterizedTest
    @MethodSource("b16.engine.Strategies#all")
    void queryBeforeBuildIsRejected(Supplier<SalesIndex> f) {
        assertThrows(IllegalArgumentException.class, () -> f.get().rangeSum(1, 1));
    }

    @org.junit.jupiter.api.Test
    void appendBeyondCapacityIsRejected() {
        SalesIndex[] all = {new NaiveScan(4), new PrefixSum(4), new FenwickTree(4), new SegmentTree(4)};
        for (SalesIndex idx : all) {
            idx.build(new long[] {1, 2, 3, 4});
            IllegalStateException e = assertThrows(IllegalStateException.class, () -> idx.append(5));
            assertTrue(e.getMessage().contains("capacity"));
            assertEquals(10, idx.rangeSum(1, 4));
        }
    }

    @org.junit.jupiter.api.Test
    void nonPowerOfTwoCapacityWorks() {
        SalesIndex[] all = {new NaiveScan(6), new PrefixSum(6), new FenwickTree(6), new SegmentTree(6)};
        for (SalesIndex idx : all) {
            idx.build(new long[] {1, 2, 3, 4, 5, 6});
            assertEquals(21, idx.rangeSum(1, 6));
            assertEquals(18, idx.rangeSum(3, 6));
        }
    }
}
