package b16.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** Kiểm thử chiến lược mở rộng SqrtDecomposition: ví dụ catalog, input sai, bộ đếm, fuzz so với NaiveScan. */
class SqrtDecompositionTest {

    @Test
    void catalogExample() {
        SalesIndex s = new SqrtDecomposition(16, 2); // khối 2 ô để đoạn [2,4] trải qua nhiều khối
        s.build(new long[] {5, 2, 7, 3, 4});
        assertEquals(12L, s.rangeSum(2, 4));
        s.update(3, 10);
        assertEquals(15L, s.rangeSum(2, 4));
    }

    @Test
    void invalidInputIsRejected() {
        SalesIndex s = new SqrtDecomposition(16, 4);
        s.build(new long[] {5, 2, 7, 3, 4});
        assertThrows(IllegalArgumentException.class, () -> s.rangeSum(4, 2));
        assertThrows(IllegalArgumentException.class, () -> s.rangeSum(0, 2));
        assertThrows(IllegalArgumentException.class, () -> s.rangeSum(1, 6));
        assertThrows(IllegalArgumentException.class, () -> s.update(9, 1));
        assertThrows(IllegalArgumentException.class, () -> s.update(1, -1));
        assertThrows(IllegalArgumentException.class, () -> new SqrtDecomposition(16, 0));
        assertEquals(12L, s.rangeSum(2, 4)); // dữ liệu không đổi sau input sai
    }

    @Test
    void appendAtCapacityAndRemoveLastGuards() {
        SalesIndex s = new SqrtDecomposition(3, 2);
        s.build(new long[] {1, 2, 3});
        assertThrows(IllegalStateException.class, () -> s.append(4));
        SalesIndex one = new SqrtDecomposition(3, 2);
        one.build(new long[] {1});
        assertThrows(IllegalStateException.class, one::removeLast);
    }

    @Test
    void updateAndAppendTouchExactlyTwoCells() {
        SalesIndex s = new SqrtDecomposition(1024, 16);
        s.build(new long[] {5, 2, 7, 3, 4});
        s.update(3, 10);
        assertEquals(2L, s.getStats().elementsTouched);
        s.append(9);
        assertEquals(2L, s.getStats().elementsTouched);
    }

    @Test
    void rangeSumCostIsBoundedByTwoPartialBlocksPlusBlockSums() {
        int cap = 1024;
        int b = 16;
        SalesIndex s = new SqrtDecomposition(cap, b);
        long[] v = new long[1000];
        Random rnd = new Random(7);
        for (int i = 0; i < v.length; i++) {
            v[i] = rnd.nextInt(1000);
        }
        s.build(v);
        long bound = 2L * (b - 1) + (cap + b - 1) / b;
        for (int k = 0; k < 2000; k++) {
            int l = 1 + rnd.nextInt(v.length);
            int r = l + rnd.nextInt(v.length - l + 1);
            s.rangeSum(l, r);
            long touched = s.getStats().elementsTouched;
            assertTrue(touched <= bound, "touched " + touched + " > bound " + bound);
            if ((l - 1) / b == (r - 1) / b) {
                assertEquals((long) (r - l + 1), touched, "same block: reads each cell once");
            }
        }
    }

    @Test
    void memoryIsExact() {
        SalesIndex s = new SqrtDecomposition(1024, 16);
        s.build(new long[] {1, 2, 3});
        long expected = (1024L * 8 + 16) + (64L * 8 + 16);
        assertEquals(expected, s.getStats().indexMemoryBytes);
    }

    @Test
    void matchesNaiveScanForManyBlockSizes() {
        int[] sizes = {1, 2, 3, 7, 64, 256, 1000, 5000}; // gồm cả khối lớn hơn dung lượng
        for (int b : sizes) {
            fuzz(1000, 700, b, 3000, 100L + b);
        }
    }

    @Test
    void matchesNaiveScanAtFullScale() {
        fuzz(AbstractSalesIndex.DEFAULT_CAPACITY, 100_000, SqrtDecomposition.DEFAULT_BLOCK, 10_000, 42L);
    }

    @Test
    void appendThenRemoveLastKeepsFreeSlotsZero() {
        SalesIndex s = new SqrtDecomposition(8, 3);
        s.build(new long[] {1, 2, 3});
        s.append(10);
        s.removeLast();
        s.append(5);
        assertEquals(1L + 2 + 3 + 5, s.rangeSum(1, 4));
    }

    /** Chạy ngẫu nhiên query / update / append / removeLast, so từng đáp án với NaiveScan. */
    private static void fuzz(int cap, int n, int block, int ops, long seed) {
        Random rnd = new Random(seed);
        long[] init = new long[n];
        for (int i = 0; i < n; i++) {
            init[i] = rnd.nextInt(50_000_000);
        }
        SalesIndex sqrt = new SqrtDecomposition(cap, block);
        SalesIndex ref = new NaiveScan(cap);
        sqrt.build(init.clone());
        ref.build(init.clone());
        for (int k = 0; k < ops; k++) {
            int size = ref.size();
            int roll = rnd.nextInt(20);
            if (roll < 12) {
                int l = 1 + rnd.nextInt(size);
                int r = l + rnd.nextInt(size - l + 1);
                assertEquals(ref.rangeSum(l, r), sqrt.rangeSum(l, r), "op " + k + " [" + l + "," + r + "] B=" + block);
            } else if (roll < 17) {
                int day = 1 + rnd.nextInt(size);
                long val = rnd.nextInt(50_000_000);
                ref.update(day, val);
                sqrt.update(day, val);
            } else if (roll < 19 && size < cap) {
                long val = rnd.nextInt(50_000_000);
                ref.append(val);
                sqrt.append(val);
            } else if (size > 1) {
                ref.removeLast();
                sqrt.removeLast();
            }
            assertEquals(ref.size(), sqrt.size());
        }
        assertEquals(ref.rangeSum(1, ref.size()), sqrt.rangeSum(1, sqrt.size()));
    }
}
