package b16.gui;

public record SalesEvent(Type type, int day, long sum, int daysCovered,
                         boolean verified, StatsSnapshot stats) {
    public enum Type { STRATEGY_CHANGED, UPDATED, APPENDED, QUERIED }
}
