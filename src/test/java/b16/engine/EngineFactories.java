package b16.engine;

import java.util.function.IntFunction;
import java.util.stream.Stream;
import org.junit.jupiter.params.provider.Arguments;

/**
 * Nơi DUY NHẤT khai báo cách tạo 4 chiến lược cho các test.
 * Giả định mỗi class có constructor nhận dung lượng (int capacity).
 * Nếu constructor khác (ví dụ chỉ có new FenwickTree()), chỉ cần sửa 4 dòng dưới đây.
 */
final class EngineFactories {

    private EngineFactories() { }

    static Stream<Arguments> engines() {
        return Stream.of(
                Arguments.of("NaiveScan", (IntFunction<SalesIndex>) NaiveScan::new),
                Arguments.of("PrefixSum", (IntFunction<SalesIndex>) PrefixSum::new),
                Arguments.of("FenwickTree", (IntFunction<SalesIndex>) FenwickTree::new),
                Arguments.of("SegmentTree", (IntFunction<SalesIndex>) SegmentTree::new));
    }

    /** Bản đối chứng: luôn là NaiveScan, dung lượng mặc định. */
    static SalesIndex reference() {
        return new NaiveScan(AbstractSalesIndex.DEFAULT_CAPACITY);
    }
}
