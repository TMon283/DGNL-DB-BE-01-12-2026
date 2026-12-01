# Bài làm CinemaBox – Database + Backend

Họ tên: Hoàng Thái Minh
Mã sinh viên: HN-K24-077
Lớp: HN-K24-CNTT4

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [x] I1  - [x] I2  - [x] I3  - [x] Endpoint GET /api/movies/{id}/showtimes
- [x] F1  - [x] F2  - [x] F3  - [x] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có):

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

Trừ ghế bằng một câu UPDATE có điều kiện, chạy trong transaction của lần đặt vé:
`UPDATE showtimes SET available_seats = available_seats - :qty WHERE id = :id AND available_seats >= :qty`
(`ShowtimeSeatRepository.reserveSeats`). Kiểm tra và trừ nằm trong cùng một câu lệnh nên không có khe hở
"đọc rồi mới ghi"; CSDL khoá dòng suất chiếu tới khi transaction kết thúc, request khác vào cùng suất phải
chờ rồi đánh giá lại điều kiện trên giá trị mới nhất. Câu lệnh trả 0 dòng nghĩa là thật sự không đủ ghế → 409
NOT_ENOUGH_SEATS. Thêm ràng buộc `CHECK (available_seats >= 0)` trong schema.sql làm lưới an toàn cuối.
Mình không chọn cách đọc số ghế trong Java rồi `save()` (hai request cùng đọc 10 ghế sẽ cùng trừ → lost update),
cũng không giữ ghế trước rồi thanh toán ngoài transaction, vì khi đó ghế đang giữ cho một request sắp bị từ chối
thanh toán có thể làm request hợp lệ khác bị 409 oan. Đánh đổi: dòng suất chiếu bị khoá khoảng 80 ms trong lúc gọi
cổng thanh toán nên các lần đặt *cùng một suất* chạy tuần tự; các suất khác không bị ảnh hưởng. Kiểm chứng bằng hai
test đồng thời trong `BookingApiTest` (25 luồng tranh 10 ghế; 18 luồng lẫn request bị từ chối thanh toán).

### Cách bạn hoàn tác khi thanh toán lỗi

Toàn bộ `BookingService.create` là một `@Transactional`: trừ ghế → gọi `PaymentGateway.charge` → lưu vé CONFIRMED.
Nếu cổng ném `PaymentFailedException` (RuntimeException), Spring rollback cả transaction nên lệnh trừ ghế bị huỷ và
vé chưa từng được chèn; `GlobalExceptionHandler` trả 402 PAYMENT_FAILED. Vé chỉ được lưu sau khi đã có mã giao dịch,
nên vé CONFIRMED nào cũng có payment_ref. Giới hạn còn lại: nếu thanh toán thành công nhưng lưu vé lỗi (rất hiếm) thì
tiền đã bị trừ mà vé không có; cổng giả lập không có API hoàn tiền nên chỉ ghi nhận ở đây.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

Lớp `src/test/java/vn/rikkei/cinemabox/booking/BookingApiTest.java` (mỗi test tự tạo suất chiếu và khách riêng):

| Test | Kiểm tra |
|---|---|
| `datVeThanhCong_tra201_truGhe_luuVeConfirmedCoPaymentRef` | 201, đúng các trường, totalAmount = giá × số vé, paymentRef dạng PAY-, ghế bị trừ, vé CONFIRMED có payment_ref |
| `khachGold_duocGiam5PhanTram_lamTronXuong` | GOLD giảm 5% và làm tròn xuống (299 997 → 284 997) |
| `tinhTien_dungCongThuc` | Công thức tính tiền STANDARD/GOLD |
| `thanhToanBiTuChoi_tra402_vaHoanTacDuLieu` | Tiền > 1 000 000 → 402 PAYMENT_FAILED; số ghế giữ nguyên, không có dòng booking nào |
| `sauKhiThanhToanLoi_requestHopLeKhacVanDatDuoc` | Ghế được trả lại thật sau lỗi thanh toán: request kế tiếp vẫn đặt được |
| `khongDuGhe_tra409_khongThayDoiDuLieu` | Không đủ ghế → 409 NOT_ENOUGH_SEATS, dữ liệu không đổi |
| `datVuaDungSoGheConLai_thanhCong_veZero` | Biên: đặt đúng số ghế còn lại thì thành công, còn 0 ghế |
| `thieuTruongVaQuantityNgoaiKhoang_tra400ValidationFailedCoDetails` | Thiếu trường, quantity 6 hoặc 0 → 400 VALIDATION_FAILED, details nêu đúng tên trường |
| `bodyKhongPhaiJson_tra400BadRequest_khongPhai500` | JSON hỏng hoặc sai kiểu → 400 BAD_REQUEST, không phải 500 |
| `khachHoacSuatKhongTonTai_tra404` | Khách hoặc suất không tồn tại → 404 NOT_FOUND, không trừ ghế |
| `nhieuNguoiDatCungLuc_khongBanVuotSoGhe` | 25 luồng cùng đặt 1 vé vào suất 10 ghế: đúng 10 thành công, 15 bị 409, còn 0 ghế, tổng vé CONFIRMED = 10, không vé nào thiếu payment_ref |
| `dongThoiLanRequestBiTuChoiThanhToan_duLieuVanNhatQuan` | 18 luồng lẫn request bị từ chối thanh toán: đúng 10 request hợp lệ thành công, ghế ban đầu = ghế còn + vé CONFIRMED, không lỗi lạ |

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Cách chống bán vượt ghế khi nhiều request đặt cùng suất | Ba cách: khoá bi quan `SELECT ... FOR UPDATE`, optimistic lock `@Version` + thử lại, hoặc một câu `UPDATE ... WHERE available_seats >= qty` rồi xem số dòng bị ảnh hưởng | **Giữ** UPDATE có điều kiện: kiểm tra + trừ trong một lệnh, không cần vòng thử lại như `@Version`, ít code nhất. **Bỏ** `@Version` vì dưới tải cao nhiều request bị lỗi xung đột và phải thử lại. Kiểm chứng: test `nhieuNguoiDatCungLuc_khongBanVuotSoGhe` (25 luồng / 10 ghế phải ra đúng 10 thành công, còn 0 ghế). |
| 2 | Có nên giữ ghế ở một transaction ngắn, gọi thanh toán ngoài transaction, lỗi thì cộng ghế lại không (để không khoá dòng 80 ms)? | AI nêu cách đó và rủi ro: trong lúc ghế đang bị giữ cho request sắp bị từ chối, request hợp lệ khác có thể nhận 409 oan, và nếu bước cộng lại thất bại thì lệch số ghế | **Bỏ**, chọn một transaction duy nhất vì đề yêu cầu "chỉ từ chối 409 khi thật sự không còn đủ ghế". Kiểm chứng: test `dongThoiLanRequestBiTuChoiThanhToan_duLieuVanNhatQuan` yêu cầu đúng 10/12 request 1 vé thành công dù có request 5 vé bị từ chối chen vào. |
| 3 | Hoàn tác khi `PaymentFailedException` thế nào cho chắc | Để exception thoát khỏi phương thức `@Transactional` (RuntimeException → rollback), map sang 402 ở `GlobalExceptionHandler`; lưu vé sau khi đã có paymentRef | **Giữ**. **Sửa** thêm: bắt `DataIntegrityViolationException` khi trừ ghế để ràng buộc CHECK cũng trả 409 chứ không thành 500. Kiểm chứng: `thanhToanBiTuChoi_tra402_vaHoanTacDuLieu` và `sauKhiThanhToanLoi_requestHopLeKhacVanDatDuoc`. |
| 4 | Viết test đồng thời bằng MockMvc nhiều luồng hay cách khác | Gọi thẳng `BookingService` từ nhiều luồng, dùng `CountDownLatch` cho cùng xuất phát; kiểm tra HTTP code bằng các test MockMvc đơn luồng riêng | **Giữ**. **Sửa** một assert AI viết ban đầu ("phải có ít nhất một request bị từ chối thanh toán") vì kết quả đó phụ thuộc thứ tự luồng (request 5 vé đến muộn sẽ nhận 409 thay vì 402) → test chập chờn; thay bằng tổng 402 + 409 = 8. |
