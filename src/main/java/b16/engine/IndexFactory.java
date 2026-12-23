package b16.engine;

/** Pattern Factory: tạo chiến lược theo lựa chọn của bộ chọn trên GUI / benchmark. */
public final class IndexFactory {

    public enum Type {
        NAIVE("Naive Scan"),
        PREFIX("Prefix Sum"),
        FENWICK("Fenwick Tree"),
        SEGMENT("Segment Tree"),
        SQRT("Sqrt Decomposition"),
        LAZY_PREFIX("Lazy Prefix Sum");

        private final String displayName;

        Type(String displayName) { this.displayName = displayName; }

        public String displayName() { return displayName; }
    }

    private IndexFactory() { }

    public static SalesIndex create(Type type) {
        return create(type, AbstractSalesIndex.DEFAULT_CAPACITY);
    }

    public static SalesIndex create(Type type, int capacity) {
        if (type == null) {
            throw new IllegalArgumentException("strategy type must not be null");
        }
        switch (type) {
            case NAIVE:   return new NaiveScan(capacity);
            case PREFIX:  return new PrefixSum(capacity);
            case FENWICK: return new FenwickTree(capacity);
            case SEGMENT: return new SegmentTree(capacity);
            case SQRT:         return new SqrtDecomposition(capacity);
            case LAZY_PREFIX:  return new LazyPrefixSum(capacity);
            default: throw new IllegalArgumentException("unknown strategy " + type);
        }
    }

    /** Tạo theo tên hiển thị ("Fenwick Tree") hoặc tên enum ("FENWICK"), không phân biệt hoa thường. */
    public static SalesIndex create(String name) {
        return create(parse(name), AbstractSalesIndex.DEFAULT_CAPACITY);
    }

    public static Type parse(String name) {
        if (name != null) {
            String n = name.trim();
            for (Type t : Type.values()) {
                if (t.displayName.equalsIgnoreCase(n) || t.name().equalsIgnoreCase(n)) {
                    return t;
                }
            }
        }
        throw new IllegalArgumentException("unknown strategy: " + name);
    }
}
