package b16.gui;

import b16.engine.OpStats;

/**
 * Immutable copy of OpStats. The engine reuses one OpStats object per index,
 * so the GUI copies the numbers right after each operation.
 */
public record StatsSnapshot(String operation, long touched, long latencyNanos, long memoryBytes,
                            int[] trace, boolean traceTruncated) {

    public static StatsSnapshot of(OpStats s) {
        return new StatsSnapshot(s.lastOperation, s.elementsTouched, s.lastLatencyNanos,
                s.indexMemoryBytes, s.trace.clone(), s.traceTruncated);
    }
}
