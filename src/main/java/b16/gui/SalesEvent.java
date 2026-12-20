package b16.gui;

/** What changed in SalesDataset. Views read the rest of the state from the dataset itself. */
public record SalesEvent(Type type, int day, String message) {

    public enum Type { LOADED, STRATEGY_CHANGED, UPDATED, APPENDED, UNDONE, REDONE, QUERIED }

    public boolean isEdit() {
        return type == Type.UPDATED || type == Type.APPENDED || type == Type.UNDONE || type == Type.REDONE;
    }
}
