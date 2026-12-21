# Phần báo cáo của Quang Minh: GUI, Observer, trace động, kịch bản demo

## 1. GUI đáp ứng yêu cầu B16 (catalog p.71–72)

GUI viết bằng Swing, các biểu đồ tự vẽ bằng Java2D. Vì vậy `run.bat` chỉ cần `javac`, không cần thêm thư viện nào trên máy trình bày. Mở GUI bằng `run.bat` hoặc NetBeans → Run Project (`b16.Main`).

| Yêu cầu | Thành phần trên màn hình | Lớp |
|---|---|---|
| Chọn kích thước dữ liệu 5 / 1.000 / 100.000 ngày | Ô **Dataset** (5 ngày = ví dụ catalog [5, 2, 7, 3, 4]) | `ControlBar` |
| Chọn chiến lược Naive / Prefix / Fenwick / Segment | Ô **Strategy**, tạo index qua `IndexFactory` | `ControlBar`, `SalesDataset` |
| Chọn đoạn [L, R] inclusive | Ô **L**, **R** + nút **Query**, hoặc kéo chuột trên biểu đồ | `ControlBar`, `SalesChartPanel` |
| Sửa một ngày, thêm ngày | **Edit day** + **new value** + **Update day**; **Append value** + **Append day** | `ControlBar` |
| Biểu đồ doanh thu, tô đậm [L, R] | Biểu đồ cột (≤ 150 ngày) hoặc dải min–max + đường trung bình theo từng cột pixel (100k ngày) | `SalesChartPanel` |
| Bảng giá trị tạo nên đoạn | Bảng Day / Sales, dòng cuối cộng lại và so với ô tổng | `RangeTablePanel` |
| Ô Total Revenue: tổng, số ngày, badge Verified | Tổng (VND), số ngày = R − L + 1, badge **VERIFIED · matches NaiveScan reference** | `TotalCardPanel` |
| Update trace | Tab **Operation trace**: ô mảng / nút cây mà lần sửa và lần truy vấn gần nhất đã chạm, có hoạt ảnh | `TracePanel` |
| Biểu đồ chi phí so sánh chiến lược | Tab **Cost comparison**: replay Read-Heavy / Update-Heavy / Mixed, biểu đồ p95 latency, phần tử đã chạm, bộ nhớ | `ReplayPanel`, `CostChartPanel`, `WorkloadReplay` |
| Mượt ở 100k | Vẽ thu gọn theo pixel nhưng vẫn tính trên đủ 100.000 ô; replay chạy trong `SwingWorker` có thanh tiến độ và nút Cancel | `SalesChartPanel`, `ReplayPanel` |

![Truy vấn ví dụ catalog](screenshots/01-catalog-query.png)

## 2. Observer pattern (nơi dùng trong code)

Không dùng `java.util.Observable` vì lớp này đã deprecated từ Java 9. Nhóm tự định nghĩa interface `SalesListener`.

| Vai trò | Lớp |
|---|---|
| Subject | `SalesDataset`: giữ giá trị từng ngày, chiến lược đang chọn, bản tham chiếu `NaiveScan`, đoạn [L, R] hiện tại, lịch sử lệnh |
| Observer interface | `SalesListener.onSalesChanged(SalesEvent e)` |
| Sự kiện | `SalesEvent` gồm `LOADED`, `STRATEGY_CHANGED`, `UPDATED`, `APPENDED`, `UNDONE`, `REDONE`, `QUERIED` |
| Observers | `ControlBar`, `SalesChartPanel`, `TotalCardPanel`, `RangeTablePanel`, `TracePanel`, `ReplayPanel` (đăng ký trong `Dashboard`) |

```mermaid
classDiagram
    class SalesListener {
        <<interface>>
        +onSalesChanged(SalesEvent e)
    }
    class SalesDataset {
        -listeners List~SalesListener~
        -index SalesIndex
        -reference NaiveScan
        -history CommandHistory
        +load(name, values)
        +setStrategy(type)
        +update(day, value)
        +append(value)
        +undo()
        +redo()
        +query(l, r)
    }
    class MirroredEdit {
        +execute()
        +undo()
    }
    SalesDataset --> SalesListener : notifies
    SalesListener <|.. ControlBar
    SalesListener <|.. SalesChartPanel
    SalesListener <|.. TotalCardPanel
    SalesListener <|.. RangeTablePanel
    SalesListener <|.. TracePanel
    SalesListener <|.. ReplayPanel
    SalesDataset --> MirroredEdit : Command
    MirroredEdit ..|> Command
```

Luồng khi bấm **Update day** (sửa ngày 3 thành 10):

1. `ControlBar` gọi `SalesDataset.update(3, 10)`.
2. `SalesDataset` tạo `MirroredEdit` gồm hai `UpdateCommand`: một cho index đang chọn, một cho `NaiveScan` tham chiếu. Sau đó chạy qua `CommandHistory.execute`.
3. Nếu input sai, engine ném `IllegalArgumentException` trước khi đổi dữ liệu, nên lịch sử và dữ liệu giữ nguyên. `ControlBar` hiện thông báo lỗi.
4. Nếu đúng, `SalesDataset` sao chép `OpStats` thành `StatsSnapshot`, cập nhật giá trị ngày 3, phát sự kiện `UPDATED`, rồi tự truy vấn lại [L, R] và phát `QUERIED`.
5. Mọi observer tự vẽ lại: cột ngày 3 cao lên, bảng hiện 10, ô tổng đổi từ 12 thành 15, trace chạy hoạt ảnh.

`StatsSnapshot` cần thiết vì engine dùng lại cùng một đối tượng `OpStats` cho mọi thao tác. Nếu không sao chép, số liệu của lần sửa sẽ bị lần truy vấn ngay sau đó ghi đè.

## 3. Badge Verified: ba nơi phải cùng một đáp án

- Mỗi lần `query(L, R)`, `SalesDataset` so tổng của chiến lược đang chọn với `NaiveScan.rangeSum(L, R)`. Bằng nhau thì badge xanh **VERIFIED**, khác thì badge đỏ **MISMATCH**.
- `MirroredEdit` áp mọi sửa, thêm, hoàn tác và làm lại cho cả hai index, nên bản tham chiếu luôn cùng dữ liệu với index đang chọn.
- Bảng giá trị cộng lại các dòng của [L, R] và ghi “same as total card” khi khớp với ô tổng. Như vậy biểu đồ, bảng và ô tổng cho cùng một đáp án, đúng yêu cầu catalog p.72.

## 4. Trace động (bonus: animated update trace)

`TracePanel` đọc `StatsSnapshot.trace` (lấy từ `OpStats.trace` của engine) và tô cam các ô mảng hoặc nút cây đã chạm. Số trên mỗi ô là thứ tự chạm. `javax.swing.Timer` (260 ms một bước) làm các ô sáng lần lượt. Nút **Replay animation** chạy lại hoạt ảnh.

- Với bộ 5 ngày, index được tạo với dung lượng 16 ô (vẫn đủ chỗ cho append), nên màn hình vẽ được toàn bộ mảng hoặc cây.
- Với 1.000 và 100.000 ngày, màn hình hiện danh sách chỉ số đã chạm, tối đa 64 phần tử đầu như engine lưu.

Ví dụ trên dữ liệu catalog (dung lượng 16):

| Thao tác | Chiến lược | Vết (theo thứ tự) | Giải thích |
|---|---|---|---|
| `update(3, 10)` | Fenwick | 3 → 2 → 2 → 3 → 4 → 8 → 16 | Đọc giá trị cũ = prefix(3) − prefix(2) (ô 3, 2, rồi 2), sau đó cộng delta đi lên: 3, 4, 8, 16 |
| `rangeSum(2, 4)` | Fenwick | 4 → 1 | prefix(4) − prefix(1): ô 4 giữ tổng ngày 1–4, ô 1 giữ ngày 1 |
| `update(3, 7)` | Segment Tree | 18 → 9 → 4 → 2 → 1 | Lá của ngày 3 (16 + 3 − 1 = 18), rồi 4 nút cha tới gốc |
| `rangeSum(2, 4)` | Segment Tree | 17 → 9 | Chỉ 2 nút: lá ngày 2 và nút 9 (ngày 3–4) |

![Trace Fenwick sau khi sửa ngày 3](screenshots/02-catalog-update-fenwick-trace.png)

![Trace Segment Tree](screenshots/03-segment-tree-trace.png)

## 5. 100.000 ngày và replay workload

- **Biểu đồ:** mỗi cột pixel gom các ngày nằm dưới nó, vẽ dải min–max và đường trung bình. Mỗi lần vẽ vẫn duyệt đủ 100.000 giá trị, không làm giả số liệu.
- **Lệnh sửa:** chạy trên luồng giao diện. Fenwick và Segment chỉ chạm vài chục nút. Prefix Sum phải dựng lại phần đuôi, nhưng một lần sửa vẫn dưới 1 ms.
- **Replay (tab Cost comparison):** chạy trong `SwingWorker`, nên cửa sổ không bị treo. Có thanh tiến độ và nút Cancel. Cách đo giống `BenchmarkRunner` của Bảo Phương:
  - Mọi chiến lược chạy cùng một trace (seed cố định).
  - Trace chia thành cửa sổ 250 thao tác, chạy theo nhóm APPEND, QUERY, UPDATE.
  - Mỗi mẫu = thời gian nhóm / số thao tác. p95 lấy trên các mẫu.
  - Warm-up 5.000 thao tác trước để JIT biên dịch.
  - Một lượt riêng không đo giờ dùng để đếm phần tử đã chạm và so checksum với NaiveScan.
- **Lịch sử undo/redo** xóa khi đổi chiến lược, vì mỗi lệnh gắn với một đối tượng index cụ thể.

Số phần tử đã chạm (đo bằng `OpStats.elementsTouched`, 100.000 ngày, 20.000 thao tác, đoạn VARIED, mọi chiến lược khớp NaiveScan):

| Chiến lược | Read-Heavy: phần tử / query | Read-Heavy: phần tử / update | Update-Heavy: phần tử / update |
|---|---|---|---|
| Naive Scan | 26.652 | 1 | 1 |
| Prefix Sum | 2 | 49.335 | 50.048 |
| Fenwick Tree | 16,1 | 26,1 | 26,2 |
| Segment Tree | 11,3 | 18,0 | 18,0 |

Thời gian p95 phụ thuộc máy, nên số chính thức lấy từ kết quả benchmark của Bảo Phương. GUI dùng để minh họa trực tiếp khi demo.

![Replay so sánh chi phí](screenshots/05-workload-replay.png)

## 6. Xử lý input sai (không crash)

| Input | Kết quả trên GUI |
|---|---|
| L > R | Hộp thoại “L (4) must be <= R (2)”, giữ nguyên đoạn cũ |
| Ngày ngoài phạm vi | “day 9 out of range [1, 5]” |
| Giá trị âm | “sales value must be >= 0, got -1” |
| Giá trị không phải số | “"abc" is not a whole number. Sales are whole VND, e.g. 10 or 1500000.” |
| Append khi đầy dung lượng | “capacity 16 reached, cannot append” |
| Undo khi không còn gì để undo | Nút Undo bị mờ; Ctrl+Z chỉ phát tiếng bíp |

## 7. Kiểm thử phần GUI

`SalesDatasetTest` (JUnit) kiểm tra trên cả 4 chiến lược:

- Ví dụ catalog: 12, rồi 15 sau khi sửa, badge Verified.
- Undo/redo của update và append giữ giá trị biểu đồ và bản tham chiếu khớp nhau.
- Thứ tự sự kiện gửi tới observer là `UPDATED` rồi `QUERIED`.
- Input sai không làm đổi dữ liệu, đoạn [L, R] và lịch sử.

## 8. Kịch bản demo (khoảng 4 phút, catalog p.72)

Chuẩn bị: mở `run.bat`, cửa sổ phóng to toàn màn hình, Strategy = **Fenwick Tree**, tab **Operation trace** đang mở.

**Bước 1. Truy vấn ví dụ catalog (1 phút)**
1. Dataset = **Catalog example (5 days)**. Biểu đồ hiện 5 cột: 5, 2, 7, 3, 4.
2. Nhập L = 2, R = 4 → **Query**.
3. Chỉ cho thầy/cô: ô tổng = **12**, **3 days covered**, badge **VERIFIED**. Bảng hiện 2, 7, 3 và ghi “Sum of these 3 rows = 12”.
4. Nói: “Fenwick chỉ đọc 2 ô: ô 4 giữ tổng ngày 1–4 và ô 1 giữ ngày 1, nên 12 = (5+2+7+3) − 5.”

**Bước 2. Sửa ngày 3 từ 7 thành 10 (1 phút)**
1. Edit day = 3, new value = 10 → **Update day**.
2. Cột ngày 3 cao lên, bảng hiện 10, ô tổng = **15**, vẫn **VERIFIED**.
3. Trace chạy hoạt ảnh 3 → 2 → 2 → 3 → 4 → 8 → 16. Nói: “Chỉ khoảng log₂ N ô bị sửa, không phải dựng lại cả mảng.”
4. Bấm **Undo** → 12, **Redo** → 15 (bonus Command + undo/redo).
5. Đổi Strategy sang **Segment Tree**, sửa lại một lần để thấy cây: lá ngày 3 rồi 4 nút cha tới gốc.

**Bước 3. 100.000 ngày, so sánh chiến lược (2 phút)**
1. Dataset = **100,000 days**. Kéo chuột trên biểu đồ chọn một đoạn rộng. Badge vẫn **VERIFIED**.
2. Tab **Cost comparison** → bấm **Read-Heavy**, chờ xong, rồi bấm **Update-Heavy** (Ops = 20,000).
3. Chart = **p95 update latency**: Prefix Sum cao hơn hẳn (dựng lại cả phần đuôi), hai cây thấp.
4. Chart = **p95 query latency**: Naive Scan cao hơn hẳn (quét cả đoạn), hai cây vẫn thấp.
5. Cột **Matches NaiveScan** đều là “yes”.
6. Trả lời câu hỏi bảo vệ: “Cây Fenwick / Segment giữ cả đọc lẫn sửa ở khoảng log₂(100.000) ≈ 17 bước. Prefix Sum chỉ thắng khi dữ liệu gần như chỉ đọc.”

Phương án dự phòng: nếu máy trình bày chạy chậm, đặt Ops = 10,000. Nếu có lỗi, dùng các ảnh trong `docs/screenshots`.

## 9. Câu hỏi có thể bị hỏi về phần GUI

- **Vì sao dùng Observer?** Có 6 view cùng phụ thuộc một dữ liệu. Khi dữ liệu đổi, `SalesDataset` báo cho tất cả; controller không phải tự gọi vẽ lại từng view, và thêm view mới chỉ cần `addListener`.
- **Badge Verified tính thế nào?** So tổng của chiến lược đang chọn với `NaiveScan` sau mỗi truy vấn. Mọi lần sửa đều áp cho cả hai qua `MirroredEdit`.
- **Vì sao GUI không bị treo ở 100k?** Biểu đồ vẽ theo pixel. Thao tác đơn lẻ rất nhanh. Replay nặng chạy trong `SwingWorker`, giao diện chỉ nhận tiến độ qua `publish`/`process`.
- **Vì sao bộ 5 ngày dùng dung lượng 16?** Để vẽ được toàn bộ cây trên màn hình. Thuật toán không đổi; 1.000 và 100.000 ngày dùng dung lượng lớn (100k → 131.072 ô như benchmark).
- **Vì sao không dùng JFreeChart?** `run.bat` biên dịch bằng `javac` thuần, không có thư viện ngoài. Vẽ bằng Java2D giúp máy trình bày chỉ cần JDK.
