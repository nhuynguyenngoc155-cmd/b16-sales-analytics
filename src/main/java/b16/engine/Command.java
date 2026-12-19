package b16.engine;

/** Pattern Command: mỗi thao tác sửa dữ liệu là một đối tượng có thể thực thi và hoàn tác. */
public interface Command {
    void execute();

    void undo();

    /** Mô tả ngắn cho GUI / log, ví dụ "update day 3: 7 -> 10". */
    String describe();
}
