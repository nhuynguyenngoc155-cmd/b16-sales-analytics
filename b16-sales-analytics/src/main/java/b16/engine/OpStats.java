package b16.engine;

/** DRAFT (chốt ở M1, Trúc Phương phụ trách): số liệu đo được của thao tác gần nhất. */
public class OpStats {
    public long elementsTouched;   // scannedOrUpdatedElements
    public long lastLatencyNanos;
    public long indexMemoryBytes;  // length * 8 + 16 (long[])
}
