package b16.gui;

import static org.junit.jupiter.api.Assertions.*;

import b16.engine.IndexFactory;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** GUI model (Observer subject): catalog demo, undo/redo, Verified badge and error handling. */
class SalesDatasetTest {

    private static SalesDataset catalog(IndexFactory.Type t) {
        SalesDataset d = new SalesDataset();
        d.setStrategy(t);
        d.load("catalog", new long[] {5, 2, 7, 3, 4});
        return d;
    }

    @Test
    void catalogDemoOnEveryStrategy() {
        for (IndexFactory.Type t : IndexFactory.Type.values()) {
            SalesDataset d = catalog(t);
            d.query(2, 4);
            assertEquals(12, d.lastSum(), t.name());
            assertEquals(3, d.r() - d.l() + 1);
            assertTrue(d.lastVerified());
            d.update(3, 10);
            assertEquals(15, d.lastSum(), t.name());
            assertEquals(10, d.value(3));
            assertTrue(d.lastVerified());
        }
    }

    @Test
    void undoRedoKeepsChartValuesAndReferenceInStep() {
        for (IndexFactory.Type t : IndexFactory.Type.values()) {
            SalesDataset d = catalog(t);
            d.query(2, 4);
            d.update(3, 10);
            d.undo();
            assertEquals(12, d.lastSum(), t.name());
            assertEquals(7, d.value(3));
            d.redo();
            assertEquals(15, d.lastSum(), t.name());
            d.query(1, 5);
            d.append(6);
            d.query(1, 6);
            assertEquals(30, d.lastSum(), t.name());
            d.undo();
            assertEquals(5, d.size());
            assertEquals(5, d.r());
            assertEquals(24, d.lastSum(), t.name());
            assertTrue(d.lastVerified());
        }
    }

    @Test
    void listenersAreNotifiedForEditAndQuery() {
        SalesDataset d = catalog(IndexFactory.Type.FENWICK);
        List<SalesEvent.Type> seen = new ArrayList<>();
        d.addListener(e -> seen.add(e.type()));
        d.update(3, 10);
        assertEquals(List.of(SalesEvent.Type.UPDATED, SalesEvent.Type.QUERIED), seen);
        assertTrue(d.lastEdit().trace().length > 0);
    }

    @Test
    void badInputIsRejectedAndChangesNothing() {
        SalesDataset d = catalog(IndexFactory.Type.SEGMENT);
        d.query(2, 4);
        assertThrows(IllegalArgumentException.class, () -> d.query(4, 2));
        assertThrows(IllegalArgumentException.class, () -> d.update(9, 1));
        assertThrows(IllegalArgumentException.class, () -> d.update(2, -1));
        assertEquals(2, d.l());
        assertEquals(4, d.r());
        assertEquals(12, d.lastSum());
        assertFalse(d.canUndo());
    }
}
