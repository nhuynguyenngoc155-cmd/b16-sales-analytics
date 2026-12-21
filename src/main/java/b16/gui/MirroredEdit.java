package b16.gui;

import b16.engine.Command;

/**
 * Command that applies the same edit to the active index and to the NaiveScan reference,
 * so undo/redo keeps both in step and the Verified badge stays meaningful.
 * The active index runs first: if its input check fails, nothing has changed.
 */
final class MirroredEdit implements Command {
    private final Command onIndex;
    private final Command onReference;
    private final int day;

    MirroredEdit(Command onIndex, Command onReference, int day) {
        this.onIndex = onIndex;
        this.onReference = onReference;
        this.day = day;
    }

    int day() { return day; }

    @Override
    public void execute() {
        onIndex.execute();
        onReference.execute();
    }

    @Override
    public void undo() {
        onIndex.undo();
        onReference.undo();
    }

    @Override
    public String describe() {
        return onIndex.describe();
    }
}
