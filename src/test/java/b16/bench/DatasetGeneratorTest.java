package b16.bench;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatasetGeneratorTest {

    @Test
    void catalogExampleMatchesSpec() {
        assertArrayEquals(new long[] {5, 2, 7, 3, 4}, DatasetGenerator.catalogExample());
    }

    @Test
    void sizesAreCorrect() {
        assertEquals(5, DatasetGenerator.small(1).length);
        assertEquals(1_000, DatasetGenerator.medium(1).length);
        assertEquals(100_000, DatasetGenerator.large(1).length);
    }

    @Test
    void valuesStayInRange() {
        for (long v : DatasetGenerator.large(42)) {
            assertTrue(v >= DatasetGenerator.MIN_SALES && v <= DatasetGenerator.MAX_SALES,
                    "value out of range: " + v);
        }
    }

    @Test
    void sameSeedGivesSameData() {
        assertArrayEquals(DatasetGenerator.generate(1_000, 7), DatasetGenerator.generate(1_000, 7));
    }

    @Test
    void differentSeedGivesDifferentData() {
        assertFalse(Arrays.equals(DatasetGenerator.generate(1_000, 7), DatasetGenerator.generate(1_000, 8)));
    }

    @Test
    void invalidSizeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> DatasetGenerator.generate(0, 1));
        assertThrows(IllegalArgumentException.class,
                () -> DatasetGenerator.generate(DatasetGenerator.CAPACITY + 1, 1));
    }

    @Test
    void csvHasHeaderAndOneLinePerDay(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("sales.csv");
        long[] data = DatasetGenerator.catalogExample();
        DatasetGenerator.writeCsv(data, file);
        List<String> lines = Files.readAllLines(file);
        assertEquals(data.length + 1, lines.size());
        assertEquals("day,sales", lines.get(0));
        assertEquals("1,5", lines.get(1));
        assertEquals("5,4", lines.get(5));
    }
}
