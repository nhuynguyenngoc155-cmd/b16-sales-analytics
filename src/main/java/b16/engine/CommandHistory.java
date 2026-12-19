package b16.engine;

import java.util.ArrayDeque;
import java.util.Deque;

/** Lịch sử lệnh: hai ngăn xếp undo / redo. Thực thi lệnh mới xóa ngăn xếp redo. */
public final class CommandHistory {
    private final Deque<Command> undoStack = new ArrayDeque<>();
    private final Deque<Command> redoStack = new ArrayDeque<>();

    /** Chạy lệnh; nếu ném ngoại lệ (input sai) thì lịch sử không đổi. */
    public void execute(Command c) {
        c.execute();
        undoStack.push(c);
        redoStack.clear();
    }

    public boolean canUndo() { return !undoStack.isEmpty(); }

    public boolean canRedo() { return !redoStack.isEmpty(); }

    public Command undo() {
        if (undoStack.isEmpty()) {
            throw new IllegalStateException("nothing to undo");
        }
        Command c = undoStack.pop();
        c.undo();
        redoStack.push(c);
        return c;
    }

    public Command redo() {
        if (redoStack.isEmpty()) {
            throw new IllegalStateException("nothing to redo");
        }
        Command c = redoStack.pop();
        c.execute();
        undoStack.push(c);
        return c;
    }

    public int undoSize() { return undoStack.size(); }

    public int redoSize() { return redoStack.size(); }

    public void clear() {
        undoStack.clear();
        redoStack.clear();
    }
}
