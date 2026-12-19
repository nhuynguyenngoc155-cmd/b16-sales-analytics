package b16.engine;

/** Sửa doanh thu một ngày. Giá trị cũ được đọc ngay trước lần execute đầu để undo. */
public final class UpdateCommand implements Command {
    private final SalesIndex index;
    private final int day;
    private final long newValue;
    private long oldValue;
    private boolean captured;

    public UpdateCommand(SalesIndex index, int day, long newValue) {
        this.index = index;
        this.day = day;
        this.newValue = newValue;
    }

    @Override
    public void execute() {
        if (!captured) {
            oldValue = index.rangeSum(day, day); // ném IllegalArgumentException nếu day sai
            captured = true;
        }
        index.update(day, newValue);
    }

    @Override
    public void undo() {
        index.update(day, oldValue);
    }

    @Override
    public String describe() {
        return captured
                ? "update day " + day + ": " + oldValue + " -> " + newValue
                : "update day " + day + " -> " + newValue;
    }
}
