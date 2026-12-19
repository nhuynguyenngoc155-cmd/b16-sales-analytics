package b16.engine;

/** Thêm một ngày ở cuối. Undo bỏ ngày cuối; redo thêm lại đúng giá trị đó. */
public final class AppendCommand implements Command {
    private final SalesIndex index;
    private final long value;

    public AppendCommand(SalesIndex index, long value) {
        this.index = index;
        this.value = value;
    }

    @Override
    public void execute() {
        index.append(value);
    }

    @Override
    public void undo() {
        index.removeLast();
    }

    @Override
    public String describe() {
        return "append " + value;
    }
}
