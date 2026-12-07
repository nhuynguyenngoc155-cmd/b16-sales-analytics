package b16.engine;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Counter, memory và latency phải là số đo thật, khớp công thức. */
class StatsTest {
    private static final long[] DATA = new long[100_000];

    static {
        for (int i = 0; i < DATA.length; i++) {
            DATA[i] = i + 1;
        }
    }

    private static SalesIndex built(SalesIndex idx) {
        idx.build(DATA);
        return idx;
    }

    @Test
    void naiveTouchesEveryDayInRange() {
        SalesIndex idx = built(new NaiveScan());
        idx.rangeSum(10, 109);
        assertEquals(100, idx.getStats().elementsTouched);
        idx.update(5, 1);
        assertEquals(1, idx.getStats().elementsTouched);
    }

    @Test
    void prefixQueryIsTwoLookupsUpdateRewritesSuffix() {
        SalesIndex idx = built(new PrefixSum());
        idx.rangeSum(1, 100_000);
        assertEquals(2, idx.getStats().elementsTouched);
        idx.update(1, 5);
        assertEquals(2 + 100_000, idx.getStats().elementsTouched);
        idx.update(100_000, 5);
        assertEquals(2 + 1, idx.getStats().elementsTouched);
    }

    @Test
    void treesAreLogarithmic() {
        for (SalesIndex idx : new SalesIndex[] {built(new FenwickTree()), built(new SegmentTree())}) {
            idx.rangeSum(1, 100_000);
            assertTrue(idx.getStats().elementsTouched <= 40, idx.name() + " query too large");
            idx.update(54_321, 7);
            assertTrue(idx.getStats().elementsTouched <= 60, idx.name() + " update too large");
        }
    }

    @Test
    void memoryIsExact() {
        int cap = AbstractSalesIndex.DEFAULT_CAPACITY;
        assertEquals(cap * 8L + 16, built(new NaiveScan()).getStats().indexMemoryBytes);
        assertEquals((cap + 1) * 8L + 16, built(new PrefixSum()).getStats().indexMemoryBytes);
        assertEquals((cap + 1) * 8L + 16, built(new FenwickTree()).getStats().indexMemoryBytes);
        assertEquals(2L * cap * 8 + 16, built(new SegmentTree()).getStats().indexMemoryBytes);
    }

    @Test
    void latencyAndOperationNameAreRecorded() {
        SalesIndex idx = built(new FenwickTree());
        idx.rangeSum(1, 10);
        assertEquals("rangeSum", idx.getStats().lastOperation);
        assertTrue(idx.getStats().lastLatencyNanos >= 0);
        idx.append(3);
        assertEquals("append", idx.getStats().lastOperation);
    }
}
