package vn.rikkei.cinemabox.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.test.web.servlet.MockMvc;
import vn.rikkei.cinemabox.payment.PaymentFailedException;

/**
 * Test các tình huống khó của POST /api/bookings.
 * Mỗi test tự tạo suất chiếu và khách hàng riêng, nên không phụ thuộc dữ liệu mẫu và không ảnh hưởng nhau.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BookingApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private BookingService bookingService;

    // ---------- Luồng thành công ----------

    @Test
    void datVeThanhCong_tra201_truGhe_luuVeConfirmedCoPaymentRef() throws Exception {
        long customerId = taoKhach("STANDARD");
        long showtimeId = taoSuat(80_000, 10);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(body(customerId, showtimeId, 2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.customerId").value(customerId))
                .andExpect(jsonPath("$.showtimeId").value(showtimeId))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(160_000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentRef", startsWith("PAY-")))
                .andExpect(jsonPath("$.createdAt").isString());

        assertThat(gheConLai(showtimeId)).isEqualTo(8);
        assertThat(soVeConfirmed(showtimeId)).isEqualTo(2);
        assertThat(soVeConfirmedThieuPaymentRef(showtimeId)).isZero();
    }

    @Test
    void khachGold_duocGiam5PhanTram_lamTronXuong() throws Exception {
        long customerId = taoKhach("GOLD");
        long showtimeId = taoSuat(99_999, 10);

        // 99_999 x 3 = 299_997; giảm 5% = 284_997.15 -> làm tròn xuống 284_997
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(body(customerId, showtimeId, 3)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(284_997));
    }

    @Test
    void tinhTien_dungCongThuc() {
        assertThat(BookingService.calculateTotal(80_000, 2, "STANDARD")).isEqualTo(160_000);
        assertThat(BookingService.calculateTotal(120_000, 3, "GOLD")).isEqualTo(342_000);
        assertThat(BookingService.calculateTotal(99_999, 1, "GOLD")).isEqualTo(94_999);
    }

    // ---------- Thanh toán bị từ chối -> hoàn tác ----------

    @Test
    void thanhToanBiTuChoi_tra402_vaHoanTacDuLieu() throws Exception {
        long customerId = taoKhach("STANDARD");
        long showtimeId = taoSuat(300_000, 10);

        // 300_000 x 4 = 1_200_000 > 1_000_000 -> cổng thanh toán từ chối (sau khi đã trừ ghế)
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(body(customerId, showtimeId, 4)))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value(402))
                .andExpect(jsonPath("$.error").value("PAYMENT_FAILED"))
                .andExpect(jsonPath("$.path").value("/api/bookings"));

        assertThat(gheConLai(showtimeId)).isEqualTo(10);
        assertThat(soDongBooking(showtimeId)).isZero();
    }

    @Test
    void sauKhiThanhToanLoi_requestHopLeKhacVanDatDuoc() throws Exception {
        long customerId = taoKhach("STANDARD");
        long showtimeId = taoSuat(300_000, 5);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(body(customerId, showtimeId, 5)))
                .andExpect(status().isPaymentRequired());
        // Nếu ghế không được trả lại thì request này sẽ bị 409
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(body(customerId, showtimeId, 3)))
                .andExpect(status().isCreated());

        assertThat(gheConLai(showtimeId)).isEqualTo(2);
        assertThat(soVeConfirmed(showtimeId)).isEqualTo(3);
    }

    // ---------- Không đủ ghế ----------

    @Test
    void khongDuGhe_tra409_khongThayDoiDuLieu() throws Exception {
        long customerId = taoKhach("STANDARD");
        long showtimeId = taoSuat(50_000, 2);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(body(customerId, showtimeId, 3)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NOT_ENOUGH_SEATS"));

        assertThat(gheConLai(showtimeId)).isEqualTo(2);
        assertThat(soDongBooking(showtimeId)).isZero();
    }

    @Test
    void datVuaDungSoGheConLai_thanhCong_veZero() throws Exception {
        long customerId = taoKhach("STANDARD");
        long showtimeId = taoSuat(50_000, 3);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(body(customerId, showtimeId, 3)))
                .andExpect(status().isCreated());
        assertThat(gheConLai(showtimeId)).isZero();
    }

    // ---------- Đầu vào sai ----------

    @Test
    void thieuTruongVaQuantityNgoaiKhoang_tra400ValidationFailedCoDetails() throws Exception {
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"showtimeId\": 1, \"quantity\": 6}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[*].field", containsInAnyOrder("customerId", "quantity")));

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\": 1, \"showtimeId\": 1, \"quantity\": 0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field").value("quantity"));
    }

    @Test
    void bodyKhongPhaiJson_tra400BadRequest_khongPhai500() throws Exception {
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content("{abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\": 1, \"showtimeId\": 1, \"quantity\": \"hai\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }

    @Test
    void khachHoacSuatKhongTonTai_tra404() throws Exception {
        long customerId = taoKhach("STANDARD");
        long showtimeId = taoSuat(50_000, 10);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(body(99_999_999L, showtimeId, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(body(customerId, 99_999_999L, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        assertThat(gheConLai(showtimeId)).isEqualTo(10);
    }

    // ---------- Đồng thời ----------

    @Test
    void nhieuNguoiDatCungLuc_khongBanVuotSoGhe() throws Exception {
        long customerId = taoKhach("STANDARD");
        long showtimeId = taoSuat(50_000, 10);

        List<Callable<Object>> tasks = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            tasks.add(() -> bookingService.create(new BookingRequest(customerId, showtimeId, 1)));
        }
        KetQua kq = chayDongThoi(tasks);

        assertThat(kq.thanhCong).isEqualTo(10);
        assertThat(kq.khongDuGhe).isEqualTo(15);
        assertThat(kq.loiKhac).isEmpty();
        assertThat(gheConLai(showtimeId)).isZero();
        assertThat(soVeConfirmed(showtimeId)).isEqualTo(10);
        assertThat(soVeConfirmedThieuPaymentRef(showtimeId)).isZero();
    }

    @Test
    void dongThoiLanRequestBiTuChoiThanhToan_duLieuVanNhatQuan() throws Exception {
        long customerId = taoKhach("STANDARD");
        int gheBanDau = 10;
        long showtimeId = taoSuat(250_000, gheBanDau);

        // 12 request x 1 vé (250_000, thanh toán OK) xen kẽ 6 request x 5 vé (1_250_000, bị từ chối)
        List<Callable<Object>> tasks = new ArrayList<>();
        for (int i = 0; i < 18; i++) {
            int qty = (i % 3 == 2) ? 5 : 1;
            tasks.add(() -> bookingService.create(new BookingRequest(customerId, showtimeId, qty)));
        }
        KetQua kq = chayDongThoi(tasks);

        // Request 5 vé không bao giờ thành công, nên 10 ghế phải bán hết cho đúng 10 request 1 vé:
        // ghế bị giữ bởi request sắp bị từ chối thanh toán không được làm request hợp lệ bị 409 oan.
        assertThat(kq.loiKhac).isEmpty();
        assertThat(kq.thanhCong).isEqualTo(10);
        // 6 request 5 vé (402 hoặc 409 tuỳ thời điểm) + 2 request 1 vé đến sau khi hết ghế (409)
        assertThat(kq.tuChoiThanhToan + kq.khongDuGhe).isEqualTo(8);
        assertThat(gheConLai(showtimeId)).isZero();
        assertThat(gheBanDau).isEqualTo(gheConLai(showtimeId) + soVeConfirmed(showtimeId));
        assertThat(soVeConfirmedThieuPaymentRef(showtimeId)).isZero();
    }

    // ---------- Hỗ trợ ----------

    private static final class KetQua {
        int thanhCong;
        int khongDuGhe;
        int tuChoiThanhToan;
        final List<Throwable> loiKhac = new ArrayList<>();
    }

    /** Chạy các task cùng lúc (mỗi task một luồng, cùng xuất phát) và đếm kết quả theo loại. */
    private KetQua chayDongThoi(List<Callable<Object>> tasks) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch xuatPhat = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();
        for (Callable<Object> t : tasks) {
            futures.add(pool.submit(() -> {
                xuatPhat.await();
                return t.call();
            }));
        }
        xuatPhat.countDown();
        KetQua kq = new KetQua();
        for (Future<Object> f : futures) {
            try {
                f.get(60, TimeUnit.SECONDS);
                kq.thanhCong++;
            } catch (ExecutionException e) {
                Throwable cause = e.getCause();
                if (cause instanceof NotEnoughSeatsException) {
                    kq.khongDuGhe++;
                } else if (cause instanceof PaymentFailedException) {
                    kq.tuChoiThanhToan++;
                } else {
                    kq.loiKhac.add(cause);
                }
            } catch (Exception e) {
                kq.loiKhac.add(e);
            }
        }
        pool.shutdownNow();
        return kq;
    }

    private static String body(long customerId, long showtimeId, int quantity) {
        return "{\"customerId\": " + customerId + ", \"showtimeId\": " + showtimeId
                + ", \"quantity\": " + quantity + "}";
    }

    private long taoKhach(String memberLevel) {
        return new SimpleJdbcInsert(jdbc).withTableName("customers").usingGeneratedKeyColumns("id")
                .usingColumns("full_name", "email", "member_level")
                .executeAndReturnKey(Map.of(
                        "full_name", "Khách test",
                        "email", "test-" + UUID.randomUUID() + "@example.com",
                        "member_level", memberLevel))
                .longValue();
    }

    private long taoSuat(long price, int seats) {
        Long movieId = jdbc.queryForObject("SELECT MIN(id) FROM movies", Long.class);
        Long roomId = jdbc.queryForObject("SELECT MIN(id) FROM rooms", Long.class);
        return new SimpleJdbcInsert(jdbc).withTableName("showtimes").usingGeneratedKeyColumns("id")
                .usingColumns("movie_id", "room_id", "start_time", "price", "available_seats")
                .executeAndReturnKey(Map.of(
                        "movie_id", movieId,
                        "room_id", roomId,
                        "start_time", java.sql.Timestamp.valueOf("2026-12-20 19:00:00"),
                        "price", price,
                        "available_seats", seats))
                .longValue();
    }

    private int gheConLai(long showtimeId) {
        return jdbc.queryForObject("SELECT available_seats FROM showtimes WHERE id = ?", Integer.class, showtimeId);
    }

    private int soVeConfirmed(long showtimeId) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(quantity), 0) FROM bookings "
                + "WHERE showtime_id = ? AND status = 'CONFIRMED'", Integer.class, showtimeId);
    }

    private int soVeConfirmedThieuPaymentRef(long showtimeId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM bookings WHERE showtime_id = ? "
                + "AND status = 'CONFIRMED' AND payment_ref IS NULL", Integer.class, showtimeId);
    }

    private int soDongBooking(long showtimeId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM bookings WHERE showtime_id = ?", Integer.class, showtimeId);
    }
}
