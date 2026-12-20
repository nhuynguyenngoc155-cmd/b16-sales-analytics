# B16 – Live Sales Analytics with Dynamic Range Queries

Nhóm: Trúc Phương (engine), Bảo Phương (test, benchmark, báo cáo), Quang Minh (GUI)  
Trình bày: **20/12/2026**. Ngôn ngữ: Java 17, Maven.

## Chạy dự án
**Mở GUI:** double-click `run.bat` (Windows, cần JDK 17+ trong PATH), hoặc NetBeans → Run Project (main class `b16.Main`).

```bash
mvn test        # chạy toàn bộ test
mvn compile     # biên dịch
```
Yêu cầu: JDK 17+, Maven 3.9+.

## Cấu trúc
| Thư mục | Nội dung | Phụ trách |
|---|---|---|
| `src/main/java/b16/engine` | SalesIndex, 4 chiến lược, OpStats, Factory, Command | Trúc Phương |
| `src/main/java/b16/gui` | Dashboard Swing (vẽ biểu đồ bằng Java2D), Observer, trace động | Quang Minh |
| `src/main/java/b16/bench` | Sinh dữ liệu, workload, BenchmarkRunner, Verifier | Bảo Phương |
| `src/test/java/b16` | JUnit, fuzz test so với NaiveScan | Bảo Phương |
| `data/` | Dataset sinh ra (CSV không commit) | Bảo Phương |

## Quy tắc làm việc (Git chiếm 10 điểm)
1. Mỗi người làm trên **branch riêng**, ví dụ `engine-fenwick`, `gui-chart`, `bench-runner`.
2. Merge vào `main` bằng **Pull Request**, có **1 người khác review**.
3. **Commit nhỏ, thường xuyên**: mỗi người ít nhất 1 commit có ý nghĩa mỗi ngày làm việc. Message rõ ràng, ví dụ `Add Fenwick rangeSum with node counter`. Không upload cả dự án một lần.
4. Một việc chỉ "xong" khi đã merge vào `main` và kết quả khớp NaiveScan.
5. Sau **15/12**: chỉ sửa lỗi, không thêm tính năng.
6. Quy ước chung: chỉ số 1-based, doanh thu `long`, đo thời gian bằng `System.nanoTime()` sau khi warm-up.

## Mốc quan trọng
| Ngày | Mốc |
|---|---|
| 30/11 | Kickoff, mọi người push commit đầu |
| 2/12 | M1 Chốt thiết kế |
| 6/12 | M2 Engine xong |
| 11/12 | M3 GUI tích hợp |
| 15/12 | M4 Benchmark + đóng băng tính năng |
| 18/12 | M5 Báo cáo + slide |
| 20/12 | Trình bày |
