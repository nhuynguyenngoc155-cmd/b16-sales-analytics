package b16.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;
import org.junit.jupiter.api.Test;

class LazyStrategiesTest {

    private static final long[] CATALOG = {5, 2, 7, 3, 4};

    @Test
    void catalogExample() {
        SalesIndex s = new LazyPrefixSum(8);
        s.build(CATALOG.clone());
        assertEquals(12, s.rangeSum(2, 4));
        s.update(3, 10);
        assertEquals(15, s.rangeSum(2, 4));
        s.append(6);
        assertEquals(30, s.rangeSum(1, 6));
    }

    @Test
    void lazyPrefixUpdateIsConstantAndQueryRepairsOnce() {
        LazyPrefixSum s = new LazyPrefixSum(1024);
        long[] init = new long[1000];
        for (int i = 0; i < init.length; i++) init[i] = i + 1;
        s.build(init);
        s.update(1, 100);
        assertEquals(1, s.getStats().elementsTouched);
        s.update(2, 100);
        s.update(3, 100);
        assertEquals(0, s.validPrefix());
        long expected = 300 + (4 + 1000) * 997L / 2;
        assertEquals(expected, s.rangeSum(1, 1000));
        assertEquals(1000 + 2, s.getStats().elementsTouched); // dựng 1000 ô một lần + 2 lần đọc
        assertEquals(1000, s.validPrefix());
        assertEquals(expected, s.rangeSum(1, 1000));
        assertEquals(2, s.getStats().elementsTouched);        // lần hai: O(1)
    }

    @Test
    void lazyPrefixUpdateNearTailIsCheap() {
        LazyPrefixSum s = new LazyPrefixSum(1024);
        s.build(new long[1000]);
        s.rangeSum(1, 1000);
        s.update(998, 5);
        s.rangeSum(1, 1000);
        assertEquals(3 + 2, s.getStats().elementsTouched);    // chỉ dựng lại 998..1000
    }

    @Test
    void removeLastThenAppendKeepsFreeSlotsZero() {
        LazyPrefixSum s = new LazyPrefixSum(16);
        s.build(CATALOG.clone());
        s.rangeSum(1, 5);
        s.removeLast();
        s.append(1);
        assertEquals(5 + 2 + 7 + 3 + 1, s.rangeSum(1, 5));
    }

    @Test
    void matchesNaiveScanUnderRandomOps() {
        for (int cap : new int[] {1, 2, 3, 5, 16, 100, 1000}) {
            Random rnd = new Random(1000 + cap);
            LazyPrefixSum lp = new LazyPrefixSum(cap);
            NaiveScan ref = new NaiveScan(cap);
            int n0 = Math.max(1, cap / 2);
            long[] init = new long[n0];
            for (int i = 0; i < n0; i++) init[i] = rnd.nextInt(1000);
            lp.build(init.clone());
            ref.build(init.clone());
            for (int step = 0; step < 4000; step++) {
                int op = rnd.nextInt(4);
                int size = ref.size();
                if (op == 0 && size < cap) {
                    long v = rnd.nextInt(1000);
                    lp.append(v); ref.append(v);
                } else if (op == 1 && size > 1) {
                    lp.removeLast(); ref.removeLast();
                } else if (op == 2) {
                    int d = 1 + rnd.nextInt(size);
                    long v = rnd.nextInt(1000);
                    lp.update(d, v); ref.update(d, v);
                }
                size = ref.size();
                int l = 1 + rnd.nextInt(size);
                int r = l + rnd.nextInt(size - l + 1);
                assertEquals(ref.rangeSum(l, r), lp.rangeSum(l, r), "cap=" + cap + " step=" + step);
            }
        }
    }

    @Test
    void matchesNaiveAtFullScale() {
        Random rnd = new Random(42);
        int n = 100_000;
        long[] init = new long[n];
        for (int i = 0; i < n; i++) init[i] = rnd.nextInt(100_000);
        SalesIndex[] all = {new NaiveScan(), new LazyPrefixSum()};
        for (SalesIndex s : all) s.build(init.clone());
        for (int step = 0; step < 6000; step++) {
            if (rnd.nextInt(3) == 0) {
                int d = 1 + rnd.nextInt(n);
                long v = rnd.nextInt(100_000);
                for (SalesIndex s : all) s.update(d, v);
            }
            int l = 1 + rnd.nextInt(n);
            int r = l + rnd.nextInt(n - l + 1);
            assertEquals(all[0].rangeSum(l, r), all[1].rangeSum(l, r));
        }
    }

    @Test
    void memoryIsExact() {
        SalesIndex s = new LazyPrefixSum(16);
        s.build(CATALOG.clone());
        assertEquals(2 * OpStats.longArrayBytes(16 + 1), s.getStats().indexMemoryBytes);
    }
}
