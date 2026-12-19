package b16.engine;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import org.junit.jupiter.api.Test;

class FactoryCommandTraceTest {

    private static SalesIndex built(IndexFactory.Type t) {
        SalesIndex s = IndexFactory.create(t, 16);
        s.build(new long[] {5, 2, 7, 3, 4});
        return s;
    }

    @Test
    void factoryCreatesEveryStrategy() {
        assertTrue(IndexFactory.create(IndexFactory.Type.NAIVE, 8) instanceof NaiveScan);
        assertTrue(IndexFactory.create(IndexFactory.Type.PREFIX, 8) instanceof PrefixSum);
        assertTrue(IndexFactory.create(IndexFactory.Type.FENWICK, 8) instanceof FenwickTree);
        assertTrue(IndexFactory.create(IndexFactory.Type.SEGMENT, 8) instanceof SegmentTree);
        assertEquals(IndexFactory.Type.FENWICK, IndexFactory.parse("fenwick tree"));
        assertEquals(IndexFactory.Type.SEGMENT, IndexFactory.parse("SEGMENT"));
        assertThrows(IllegalArgumentException.class, () -> IndexFactory.parse("btree"));
        assertThrows(IllegalArgumentException.class, () -> IndexFactory.create((IndexFactory.Type) null));
    }

    @Test
    void undoRedoCatalogScenarioOnAllStrategies() {
        for (IndexFactory.Type t : IndexFactory.Type.values()) {
            SalesIndex s = built(t);
            CommandHistory h = new CommandHistory();
            assertEquals(12, s.rangeSum(2, 4));
            h.execute(new UpdateCommand(s, 3, 10));
            assertEquals(15, s.rangeSum(2, 4), t.name());
            h.undo();
            assertEquals(12, s.rangeSum(2, 4), t.name());
            h.redo();
            assertEquals(15, s.rangeSum(2, 4), t.name());
        }
    }

    @Test
    void appendUndoRedo() {
        for (IndexFactory.Type t : IndexFactory.Type.values()) {
            SalesIndex s = built(t);
            CommandHistory h = new CommandHistory();
            h.execute(new AppendCommand(s, 9));
            assertEquals(6, s.size());
            assertEquals(9, s.rangeSum(6, 6));
            assertEquals(30, s.rangeSum(1, 6));
            h.undo();
            assertEquals(5, s.size());
            assertThrows(IllegalArgumentException.class, () -> s.rangeSum(6, 6));
            h.redo();
            assertEquals(30, s.rangeSum(1, 6), t.name());
        }
    }

    @Test
    void newCommandClearsRedoAndBadCommandKeepsHistory() {
        SalesIndex s = built(IndexFactory.Type.FENWICK);
        CommandHistory h = new CommandHistory();
        h.execute(new UpdateCommand(s, 1, 100));
        h.undo();
        assertTrue(h.canRedo());
        h.execute(new UpdateCommand(s, 2, 50));
        assertFalse(h.canRedo());
        int before = h.undoSize();
        assertThrows(IllegalArgumentException.class, () -> h.execute(new UpdateCommand(s, 99, 1)));
        assertThrows(IllegalArgumentException.class, () -> h.execute(new UpdateCommand(s, 1, -5)));
        assertEquals(before, h.undoSize());
        assertThrows(IllegalStateException.class, () -> new CommandHistory().undo());
        assertThrows(IllegalStateException.class, () -> new CommandHistory().redo());
    }

    @Test
    void removeLastKeepsAtLeastOneDay() {
        SalesIndex s = IndexFactory.create(IndexFactory.Type.SEGMENT, 4);
        s.build(new long[] {1});
        assertThrows(IllegalStateException.class, s::removeLast);
    }

    @Test
    void randomUndoRedoMatchesNaive() {
        Random rnd = new Random(7);
        for (IndexFactory.Type t : IndexFactory.Type.values()) {
            SalesIndex s = IndexFactory.create(t, 64);
            SalesIndex ref = new NaiveScan(64);
            long[] init = new long[20];
            for (int i = 0; i < init.length; i++) init[i] = rnd.nextInt(1000);
            s.build(init);
            ref.build(init);
            CommandHistory h = new CommandHistory();
            CommandHistory hr = new CommandHistory();
            for (int step = 0; step < 2000; step++) {
                int op = rnd.nextInt(5);
                if (op == 0 && s.size() < 64) {
                    long v = rnd.nextInt(1000);
                    h.execute(new AppendCommand(s, v));
                    hr.execute(new AppendCommand(ref, v));
                } else if (op == 1) {
                    int d = 1 + rnd.nextInt(s.size());
                    long v = rnd.nextInt(1000);
                    h.execute(new UpdateCommand(s, d, v));
                    hr.execute(new UpdateCommand(ref, d, v));
                } else if (op == 2 && h.canUndo()) {
                    h.undo();
                    hr.undo();
                } else if (op == 3 && h.canRedo()) {
                    h.redo();
                    hr.redo();
                }
                assertEquals(ref.size(), s.size());
                int l = 1 + rnd.nextInt(s.size());
                int r = l + rnd.nextInt(s.size() - l + 1);
                assertEquals(ref.rangeSum(l, r), s.rangeSum(l, r), t.name() + " step " + step);
            }
        }
    }

    @Test
    void traceMatchesTouchedAndStructure() {
        SalesIndex f = built(IndexFactory.Type.FENWICK);
        f.rangeSum(2, 4);
        OpStats st = f.getStats();
        assertEquals(st.elementsTouched, st.trace.length); // không bị cắt ở dữ liệu nhỏ
        assertFalse(st.traceTruncated);
        assertArrayEquals(new int[] {4, 1}, st.trace); // prefix(4): 4; prefix(1): 1 -> thứ tự chạm

        SalesIndex seg = built(IndexFactory.Type.SEGMENT);
        seg.update(3, 10);
        OpStats ss = seg.getStats();
        assertEquals(ss.elementsTouched, ss.trace.length);
        assertEquals(1, ss.trace[ss.trace.length - 1]); // kết thúc ở gốc
        assertTrue(ss.trace[0] >= 8); // bắt đầu ở lá (16 ô -> leaves = 16)

        SalesIndex nv = built(IndexFactory.Type.NAIVE);
        nv.rangeSum(2, 4);
        assertArrayEquals(new int[] {2, 3, 4}, nv.getStats().trace);
    }

    @Test
    void traceIsCappedForLongScans() {
        SalesIndex nv = IndexFactory.create(IndexFactory.Type.NAIVE, 1000);
        nv.build(new long[1000]);
        nv.rangeSum(1, 1000);
        assertEquals(1000, nv.getStats().elementsTouched);
        assertEquals(OpStats.MAX_TRACE, nv.getStats().trace.length);
        assertTrue(nv.getStats().traceTruncated);
    }
}
