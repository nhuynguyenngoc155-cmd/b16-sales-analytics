package b16.engine;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Danh sách 4 chiến lược dùng chung cho các test tham số hóa. */
final class Strategies {
    private Strategies() { }

    static Stream<Supplier<SalesIndex>> all() {
        return Stream.of(NaiveScan::new, PrefixSum::new, FenwickTree::new, SegmentTree::new);
    }

    static List<Supplier<SalesIndex>> list() {
        return all().toList();
    }
}
