package b16.gui;

import b16.engine.OpStats;

public record StatsSnapshot(String operation, long touched, long latencyNanos, long memoryBytes) {
    public static StatsSnapshot of(OpStats s) {
        return new StatsSnapshot(s.lastOperation, s.elementsTouched, s.lastLatencyNanos, s.indexMemoryBytes);
    }
}
