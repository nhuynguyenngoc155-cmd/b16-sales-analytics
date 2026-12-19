# Phần báo cáo của Trúc Phương: cấu trúc dữ liệu, độ phức tạp, sơ đồ lớp, design pattern

## 1. Cấu trúc dữ liệu

Hệ thống trả lời tổng doanh thu theo đoạn ngày [L, R] (inclusive, 1-based) trên 100.000 ngày, trong khi dữ liệu vẫn được sửa (`update`) và thêm ngày mới (`append`). Doanh thu lưu bằng `long` để mọi chiến lược cho kết quả trùng khít từng chữ số, dù thứ tự cộng khác nhau.

| Chiến lược | Cấu trúc | Ý tưởng |
|---|---|---|
| Naive Scan | `long[]` | Duyệt từ L đến R. Là chuẩn đối chiếu cho mọi chiến lược khác |
| Prefix Sum | `long[]` độ dài cap+1 | `prefix[i]` = tổng ngày 1..i. Tổng đoạn = `prefix[R] - prefix[L-1]` |
| Fenwick Tree | `long[]` độ dài cap+1 | `tree[i]` giữ tổng đoạn `[i - lowbit(i) + 1, i]`. Đi lên bằng `i += i & -i`, đi xuống bằng `i -= i & -i` |
| Segment Tree | `long[]` độ dài 2·leaves, bottom-up | Lá ở `leaves + day - 1`, nút cha = tổng hai con. Truy vấn nửa mở `[lo, hi)` không đệ quy |

Dung lượng cấp sẵn 2^17 = 131.072 ô, nên `append` chỉ là cập nhật ô trống kế tiếp (ô trống luôn bằng 0). Hoàn tác `append` bằng `removeLast()`: đặt ô cuối về 0 rồi giảm `size`, nên bất biến "ô trống = 0" vẫn đúng.

Fenwick và Prefix Sum không giữ mảng giá trị riêng. Giá trị cũ của một ngày lấy bằng hiệu hai prefix, và chi phí đó được tính vào bộ đếm.

## 2. Độ phức tạp (N = số ngày, cap = dung lượng)

| Chiến lược | build | update | append | rangeSum | Bộ nhớ chỉ mục |
|---|---|---|---|---|---|
| Naive Scan | O(N) | O(1) | O(1) | O(R-L+1), tệ nhất O(N) | cap·8 + 16 B |
| Prefix Sum | O(N) | O(N - day) , tệ nhất O(N) | O(1) | O(1), 2 lần đọc | (cap+1)·8 + 16 B |
| Fenwick Tree | O(cap) | O(log cap) | O(log cap) | O(log cap) | (cap+1)·8 + 16 B |
| Segment Tree | O(N + leaves) | O(log leaves) | O(log leaves) | O(log leaves) | 2·leaves·8 + 16 B |

Với cap = 131.072, log₂ cap = 17: một thao tác cây chạm tối đa khoảng 17 nút (Fenwick `update` chạm khoảng 2·17 vì phải đọc giá trị cũ, rồi cộng delta). Số liệu thực: Prefix Sum `update` ngày 1 chạm 2 + N ô, tức 100.002 ô trên 100k ngày. Các con số này lấy từ bộ đếm `OpStats.elementsTouched`, không ước lượng.

Đánh đổi: Prefix Sum đọc O(1) nhưng sửa O(N), nên chỉ thắng khi dữ liệu gần như chỉ đọc. Hai cây giữ cả đọc và sửa ở O(log N). Segment Tree tốn bộ nhớ gấp khoảng 2 lần Fenwick và cho phép mở rộng sang phép gộp khác tổng. Fenwick gọn hơn, hằng số nhỏ hơn.

## 3. Đo lường và vết thao tác

`AbstractSalesIndex` (Template Method) bọc mọi thao tác công khai: kiểm tra đầu vào, đặt lại bộ đếm, đo `System.nanoTime()`, rồi ghi vào `OpStats`: tên thao tác, số ô/nút đã chạm, độ trễ, bộ nhớ chính xác (length·8 + 16).

Vết (`OpStats.trace`) là danh sách ô mảng (Naive, Prefix, Fenwick, 1-based) hoặc id nút heap (Segment Tree, gốc = 1) theo thứ tự chạm, tối đa 64 phần tử đầu (`traceTruncated = true` nếu còn nữa). GUI dùng để vẽ "update trace". Ví dụ: Fenwick `rangeSum(2, 4)` trên 5 ngày có vết `[4, 1]`.

## 4. Design pattern (nơi dùng trong code)

| Pattern | Lớp | Vai trò |
|---|---|---|
| Strategy | `SalesIndex` + `NaiveScan`, `PrefixSum`, `FenwickTree`, `SegmentTree` | Bốn thuật toán hoán đổi sau một giao diện, GUI và benchmark không biết chiến lược cụ thể |
| Template Method | `AbstractSalesIndex` | Khung chung (kiểm tra, đo, ghi stats), lớp con chỉ viết `doBuild/doUpdate/doAppend/doRangeSum` |
| Factory | `IndexFactory` | Tạo chiến lược từ `Type` hoặc tên hiển thị ("Fenwick Tree"), dùng cho bộ chọn chiến lược |
| Command | `Command`, `UpdateCommand`, `AppendCommand`, `CommandHistory` | Mỗi lần sửa là một đối tượng thực thi và hoàn tác được. Hai ngăn xếp undo/redo. `UpdateCommand` đọc giá trị cũ trước lần chạy đầu; lệnh sai đầu vào ném ngoại lệ và không vào lịch sử |
| Observer | `SalesDataset`, `SalesListener`, các view (phía GUI, Quang Minh) | View tự vẽ lại khi dữ liệu đổi |

## 5. Kiểm thử liên quan

`FactoryCommandTraceTest`: factory tạo đúng lớp và báo lỗi tên lạ; undo/redo đúng với ví dụ catalog (12 → 15 → 12 → 15) trên cả 4 chiến lược; undo/redo `append`; lệnh mới xóa ngăn xếp redo; lệnh sai không làm đổi lịch sử; 2000 bước ngẫu nhiên (append, update, undo, redo) trên mỗi chiến lược khớp NaiveScan; vết khớp bộ đếm và bị cắt đúng ở 64 phần tử.
