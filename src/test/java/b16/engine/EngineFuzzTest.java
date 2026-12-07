package b16.engine;

import static org.junit.jupiter.api.Assertions.*;

import b16.bench.DatasetGenerator;
import b16.bench.Operation;
import b16.bench.WorkloadGenerator;
import b16.bench.WorkloadGenerator.RangeMode;
import java.util.List;
import java.util.function.IntFunction;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Fuzz test: replay 10.000 thao tác ngẫu nhiên trên NaiveScan (đối chứng) và trên từng
 * chiến lược, so từng câu trả lời. Yêu cầu: 0 sai lệch.
 * Nếu test đỏ, message ghi rõ thao tác thứ mấy, kiểu tải, cỡ dữ liệu và seed
 * để tái hiện lỗi và báo cho người viết engine.
 */
class EngineFuzzTest {

    private static final String SRC = "b16.engine.EngineFactories#engines";
    private static final int OPS = 10_000;
    private static final int[] SIZES = {5, 1_000, DatasetGenerator.SIZE_LARGE};
    private static final long[] SEEDS = {1L, 2L};

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void readHeavyMatchesReference(String name, IntFunction<SalesIndex> f) {
        runAll(name, f, "readHeavy");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void updateHeavyMatchesReference(String name, IntFunction<SalesIndex> f) {
        runAll(name, f, "updateHeavy");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void mixedMatchesReference(String name, IntFunction<SalesIndex> f) {
        runAll(name, f, "mixed");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource(SRC)
    void wideAndShortRangesMatchReference(String name, IntFunction<SalesIndex> f) {
        for (RangeMode mode : new RangeMode[] {RangeMode.SHORT, RangeMode.WIDE}) {
            long[] data = DatasetGenerator.generate(1_000, 77);
            List<Operation> trace = WorkloadGenerator.mixed(1_000, OPS, mode, 77);
            replayAndCompare(f.apply(AbstractSalesIndex.DEFAULT_CAPACITY), data, trace,
                    name + " mode=" + mode + " seed=77");
        }
    }

    private static void runAll(String name, IntFunction<SalesIndex> f, String kind) {
        for (int size : SIZES) {
            for (long seed : SEEDS) {
                long[] data = DatasetGenerator.generate(size, seed);
                List<Operation> trace;
                switch (kind) {
                    case "readHeavy":
                        trace = WorkloadGenerator.readHeavy(size, OPS, RangeMode.VARIED, seed);
                        break;
                    case "updateHeavy":
                        trace = WorkloadGenerator.updateHeavy(size, OPS, RangeMode.VARIED, seed);
                        break;
                    default:
                        trace = WorkloadGenerator.mixed(size, OPS, RangeMode.VARIED, seed);
                        break;
                }
                String label = name + " " + kind + " size=" + size + " seed=" + seed;
                replayAndCompare(f.apply(AbstractSalesIndex.DEFAULT_CAPACITY), data, trace, label);
            }
        }
    }

    private static void replayAndCompare(SalesIndex sut, long[] data, List<Operation> trace,
                                         String label) {
        SalesIndex ref = EngineFactories.reference();
        ref.build(data);
        sut.build(data);

        for (int i = 0; i < trace.size(); i++) {
            Operation op = trace.get(i);
            switch (op.type()) {
                case QUERY: {
                    long expected = ref.rangeSum(op.a(), op.b());
                    long actual = sut.rangeSum(op.a(), op.b());
                    assertEquals(expected, actual,
                            label + ": mismatch at op #" + i + " " + op);
                    break;
                }
                case UPDATE:
                    ref.update(op.a(), op.value());
                    sut.update(op.a(), op.value());
                    break;
                default: // APPEND
                    ref.append(op.value());
                    sut.append(op.value());
                    break;
            }
        }

        assertEquals(ref.size(), sut.size(), label + ": size differs at the end");
        assertEquals(ref.rangeSum(1, ref.size()), sut.rangeSum(1, sut.size()),
                label + ": total differs at the end");
    }
}
