# Phần mở rộng B16: sqrt-decomposition và bốn thực nghiệm về điểm hòa vốn

Câu hỏi của phần này: *không cấu trúc nào thắng mọi workload, vậy mỗi cấu trúc thắng ở đâu, và có dự đoán được điểm đổi chiều bằng công thức không?*

Mã nguồn: `SqrtDecomposition` (engine), `BenchmarkExtensions` (thực nghiệm), `SqrtDecompositionTest` (test).
Số liệu thô: `docs/results/ext_*.csv`. Chạy lại: `java -cp target/classes b16.bench.BenchmarkExtensions all` (khoảng 4 phút; ghi vào `data/ext_*.csv`, thư mục này bị `.gitignore` chặn).

## 1. Chiến lược thứ 5: sqrt-decomposition

Chia mảng thành khối dài B ô, mỗi khối giữ sẵn tổng.

| Thao tác | Cách làm | Độ phức tạp | Chạm (đếm) |
|---|---|---|---|
| update / append | sửa ô, cộng delta vào tổng khối | O(1) | đúng 2 ô |
| rangeSum | cộng lẻ hai đầu + cộng các tổng khối ở giữa | O(B + N/B) | tệ nhất 2(B−1) + N/B |
| Bộ nhớ | mảng giá trị + mảng tổng khối | O(N) | 8·cap + 8·⌈cap/B⌉ byte (cộng phần đối tượng) |

Vị trí trên đường đánh đổi: update rẻ nhất (như Naive), query rẻ hơn Naive nhiều lần nhưng đắt hơn hai cây. Ngược với Prefix (query rẻ nhất, update đắt nhất).

**Chọn B.** Tệ nhất: chi phí query ≤ 2(B−1) + N/B, nhỏ nhất ở B = √(N/2) ≈ 224. Với đoạn rộng (độ dài trung bình ≈ 0,75N): chi phí trung bình ≈ B + 0,75N/B, nhỏ nhất ở B = √(0,75N) ≈ 274.

### Thực nghiệm 1: quét B (N = 100.000, mọi kết quả khớp NaiveScan)

Đoạn rộng (WIDE), số phần tử chạm trung bình mỗi query:

| B | 64 | 128 | 181 | 256 | 362 | 1024 | 2048 |
|---|---|---|---|---|---|---|---|
| Đo được | 1237,5 | 714,8 | 596,4 | **550,0** | 569,8 | 1117,6 | 2163,0 |
| Công thức B + 0,75N/B | 1235,9 | 713,9 | 595,4 | **549,0** | 569,2 | 1097,2 | 2084,6 |

- Công thức khớp số đo trong khoảng 0,2% với B từ 64 đến 362, lệch 1,9% ở B = 1024 và 3,8% ở B = 2048. Cực tiểu đo được nằm ở B = 256, đúng vùng dự đoán (274).
- Đoạn VARIED (trộn ngắn, vừa, rộng): tốt nhất ở B = 181 (283,9 phần tử), gần B = 256 (290,1).
- Đoạn SHORT (≤ 100 ngày): B nhỏ tốt hơn (B = 16 chạm 17,8 phần tử; từ B ≥ 128 chạm 50,6, bằng Naive), vì đoạn ngắn nằm gọn trong một khối.
- Kết luận: B tối ưu phụ thuộc phân bố độ dài đoạn. B = 256 là lựa chọn an toàn cho đoạn rộng và hỗn hợp.

## 2. Thực nghiệm 2: độ dài đoạn bao nhiêu thì cây thắng Naive (chỉ query, độ dài cố định mỗi mức)

Điểm hòa vốn = độ dài nhỏ nhất mà từ đó chiến lược thắng Naive ở mọi độ dài lớn hơn đã thử.

| Chiến lược | Theo số phần tử chạm | Theo thời gian (p95) |
|---|---|---|
| Fenwick | 32 | 32 |
| Segment tree | 2 | khoảng 32 (ở 32 chỉ hơn ~1%, trong sai số) |
| Sqrt (B=256) | 512 | 512 |

- Fenwick chạm khoảng 16 nút với mọi độ dài thường gặp (còn 6 nút khi đoạn phủ cả mảng), nên thắng Naive về số phần tử khi độ dài > 16 (mức thử gần nhất là 32). Segment chạm ít hơn (1,5 phần tử ở độ dài 2; 11 ở độ dài 2048), thắng sớm hơn.
- Sqrt có chi phí bằng Naive cho đến khi đoạn dài hơn một khối (256), rồi tăng rất chậm: ở độ dài 100.000 chỉ chạm 805 phần tử, so với Naive 100.000.
- Ví dụ thời gian (p95, ns/query): độ dài 16: Naive 120, Fenwick 156. Độ dài 2048: Naive 2.356, Prefix 125, Fenwick 192, Segment 306, Sqrt 960. Độ dài 100.000: Naive 148.567, Prefix 103, Fenwick 140, Segment 106, Sqrt 1.785.
- Ở độ dài lớn Prefix và hai cây ngang nhau về thời gian (100 đến 300 ns) và đều nhanh hơn Naive hàng trăm đến hàng nghìn lần.

## 3. Thực nghiệm 3: tỉ lệ update bao nhiêu thì Prefix thua cây (đoạn VARIED)

Mô hình: chi phí mỗi thao tác c(f) = (1−f)·q + f·u, với f là tỉ lệ update. Từ số phần tử đo trên workload cân bằng: Prefix q = 2,0, u = 49.717,9; Fenwick q = 16,1, u = 26,2. Hai chi phí bằng nhau khi

f* = (qF − qP) / ((qF − qP) + (uP − uF)) = 14,1 / (14,1 + 49.691,7) = **0,0284%**.

| Tỉ lệ update | 0,02% | 0,03% | 0,1% | 0,2% | 1% | 10% | 50% |
|---|---|---|---|---|---|---|---|
| Prefix, phần tử/thao tác | 12,3 | 18,5 | 50,6 | 105,6 | 471,3 | 4.982 | 24.867 |
| Fenwick, phần tử/thao tác | 16,1 | 16,1 | 16,1 | 16,1 | 16,2 | 17,1 | 21,1 |
| Prefix, ns/thao tác | 125 | 98 | 128 | 157 | 414 | 3.690 | 19.112 |
| Fenwick, ns/thao tác | 159 | 157 | 155 | 132 | 133 | 132 | 186 |

- **Theo số phần tử: công thức đúng.** Fenwick bắt đầu rẻ hơn ở 0,03% (Prefix còn rẻ hơn ở 0,02%), dự đoán 0,0284%.
- **Theo thời gian: điểm hòa vốn muộn hơn khoảng 7 lần**, ở khoảng 0,2% (ở 0,1% Prefix còn nhanh hơn: 128 ns so với 155 ns).
- Giải thích: mỗi update của Prefix tốn ~47 µs cho ~50.000 phần tử (khoảng 1 ns/phần tử, vòng lặp tuần tự), trong khi mỗi query của Fenwick hơn Prefix 14 phần tử nhưng chậm hơn khoảng 50 ns (khoảng 3–4 ns/phần tử, đi lên cây theo chuỗi phụ thuộc). Phần tử của cây đắt hơn khoảng 3–4 lần, nên điểm hòa vốn theo thời gian lùi về sau. Đây là giả thuyết hợp lý (truy cập tuần tự thân thiện với cache), chưa được kiểm chứng bằng công cụ đo cache.
- Hệ quả khi bảo vệ: "Prefix chỉ thắng khi dữ liệu gần như chỉ đọc" đúng, và con số cụ thể là dưới khoảng 1 update trên 3.500 thao tác theo phần tử, khoảng 1 trên 500 theo thời gian đo.

## 4. Thực nghiệm 4: vị trí update (trộn query VARIED và update, chỉ đổi vị trí update)

Phần tử chạm mỗi update (tốt nhất / trung bình / xấu nhất):

| Chiến lược | Cuối mảng (TAIL) | Đều (UNIFORM) | "Nóng" (HOT) | Đầu mảng (HEAD) |
|---|---|---|---|---|
| Naive | 1,0 | 1,0 | 1,0 | 1,0 |
| Prefix | **52,5** | 49.990 | 47.414 | **99.953** |
| Fenwick | 25,9 | 26,2 | 25,9 | 21,2 |
| Segment | 18,0 | 18,0 | 18,0 | 18,0 |
| Sqrt (B=256) | 2,0 | 2,0 | 2,0 | 2,0 |

- Prefix là cấu trúc duy nhất mà vị trí update quyết định chi phí: từ ~50 (sửa ngày cuối) đến ~100.000 (sửa ngày đầu), tức tốt nhất O(1), trung bình O(N/2), xấu nhất O(N). Thời gian p95 của update: TAIL 257 ns, UNIFORM 46.951 ns, HEAD 98.467 ns.
- Hai cây gần như không đổi theo vị trí. Fenwick dao động nhẹ (21 đến 26 nút) vì độ dài đường đi lên phụ thuộc cấu trúc bit của chỉ số.
- "Nóng" (90% update dồn vào 100 ngày ngẫu nhiên) cho kết quả gần UNIFORM, vì các ngày nóng nằm rải trên mảng nên vị trí trung bình vẫn ở giữa.

## 5. Tổng kết và hạn chế

| Chiến lược | Query | Update | Thắng khi |
|---|---|---|---|
| Naive | O(len) | O(1) | đoạn ngắn (dưới ~32 ngày) |
| Prefix | O(1) | O(N − day) | gần như chỉ đọc (dưới ~0,03% update theo phần tử, ~0,2% theo thời gian) |
| Sqrt | O(B + N/B) | O(1) | update nhiều, query vừa phải, cần cài đặt đơn giản |
| Fenwick, Segment | O(log N) | O(log N) | mọi workload hỗn hợp hoặc chưa biết trước |

Lưu ý khi trích số liệu:
- Thời gian đo ở mức vài trăm nanogiây rất nhiễu và phụ thuộc máy; mọi mốc thời gian là trung vị của 5 lần đo trên một máy duy nhất. Các số phần tử chạm là xác định và không đổi giữa các lần chạy. Nên lập luận bằng số phần tử, dùng thời gian để xác nhận, và chạy lại trên máy trình bày.
- Mỗi thao tác của engine có chi phí cố định ~100 ns do đo giờ và ghi `OpStats` (gọi `nanoTime` hai lần, sao chép vết). Chi phí này giống nhau cho mọi chiến lược nên làm các mức nhỏ hơn ~100 ns không phân biệt được.
- Test của lớp mới đã chạy bằng bộ chạy JUnit giả; cần chạy `mvn test` thật trước khi push.

## 6. Hai chiến lược "lười" và thực nghiệm 5, 6

Hai lớp mới, đều nằm trong `IndexFactory.Type` (cùng với `SQRT`) nên GUI chọn được cả bảy chiến lược.

**LazyPrefixSum.** Giữ mảng giá trị và mảng prefix, chỉ tin `P[0..valid]`. update/append O(1) (chạm 1 ô, hạ `valid` xuống `day − 1`). Query dựng bù `P[valid+1..r]` đúng một lần rồi O(1). Tệ nhất (xen kẽ update đầu mảng với query cuối mảng) vẫn O(N) mỗi cặp, như PrefixSum thường.

### Thực nghiệm 5: k update rải đều rồi 1 query toàn mảng (N = 100.000)

| k | Prefix, phần tử | LazyPrefix, phần tử | Fenwick, phần tử | Prefix, ns | LazyPrefix, ns | Fenwick, ns |
|---|---|---|---|---|---|---|
| 1 | 49.948 | 49.947 | 32 | 37.503 | 78.760 | 392 |
| 4 | 198.106 | 79.924 | 110 | 180.327 | 123.824 | 1.212 |
| 16 | 804.073 | 94.431 | 424 | 737.253 | 151.195 | 3.466 |
| 64 | 3.217.308 | 98.315 | 1.679 | 2.833.001 | 158.830 | 13.362 |
| 256 | 12.721.970 | 99.833 | 6.709 | 17.132.870 | 169.812 | 46.456 |
| 1024 | 51.260.205 | 100.927 | 26.778 | 71.711.154 | 278.608 | 169.391 |

- LazyPrefix có chi phí bị chặn quanh N (khoảng 100.000 phần tử) bất kể k, còn Prefix tăng tuyến tính theo k. Từ k = 4 LazyPrefix nhanh hơn Prefix; ở k = 1024 nhanh hơn khoảng 250 lần theo thời gian.
- Ở k = 1 LazyPrefix chậm hơn Prefix (78,8 µs so với 37,5 µs) dù số phần tử như nhau: nó ghi vào hai mảng và rebuild trong lúc query. Lazy không miễn phí ở workload đã đúng sẵn.
- LazyPrefix **không** thắng Fenwick trong khoảng k đã thử: Fenwick vẫn rẻ hơn ở k = 1024 (26.778 so với 100.927 phần tử). Ngoại suy từ số phần tử/update của Fenwick (~26), hai đường cắt nhau ở k khoảng 100.000 / 26 ≈ 3.800; điểm này chưa được đo.
- Kết luận: lazy cứu Prefix khỏi cái giá O(N) mỗi update khi update đến thành loạt, nhưng không thay được cây ở workload hỗn hợp.
