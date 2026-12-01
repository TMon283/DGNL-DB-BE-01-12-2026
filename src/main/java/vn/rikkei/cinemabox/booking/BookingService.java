package vn.rikkei.cinemabox.booking;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;
import vn.rikkei.cinemabox.customer.Customer;
import vn.rikkei.cinemabox.customer.CustomerRepository;
import vn.rikkei.cinemabox.payment.PaymentGateway;
import vn.rikkei.cinemabox.showtime.Showtime;

/**
 * Đặt vé trong MỘT transaction:
 * 1. kiểm tra khách, suất chiếu (404);
 * 2. trừ ghế bằng UPDATE có điều kiện (409 nếu không đủ) - dòng suất chiếu bị khoá tới khi commit/rollback;
 * 3. gọi cổng thanh toán - ném PaymentFailedException thì cả transaction rollback, số ghế trở về như cũ;
 * 4. lưu vé CONFIRMED kèm payment_ref rồi commit.
 */
@Service
public class BookingService {

    static final String CONFIRMED = "CONFIRMED";
    private static final String GOLD = "GOLD";

    private final BookingRepository bookingRepository;
    private final CustomerRepository customerRepository;
    private final ShowtimeSeatRepository showtimeSeatRepository;
    private final PaymentGateway paymentGateway;

    public BookingService(BookingRepository bookingRepository,
                          CustomerRepository customerRepository,
                          ShowtimeSeatRepository showtimeSeatRepository,
                          PaymentGateway paymentGateway) {
        this.bookingRepository = bookingRepository;
        this.customerRepository = customerRepository;
        this.showtimeSeatRepository = showtimeSeatRepository;
        this.paymentGateway = paymentGateway;
    }

    @Transactional
    public BookingResponse create(BookingRequest req) {
        Customer customer = customerRepository.findById(req.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng id=" + req.customerId()));
        Showtime showtime = showtimeSeatRepository.findById(req.showtimeId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy suất chiếu id=" + req.showtimeId()));

        int quantity = req.quantity();
        long totalAmount = calculateTotal(showtime.getPrice(), quantity, customer.getMemberLevel());

        reserveSeatsOrThrow(showtime.getId(), quantity);

        // Từ chối -> PaymentFailedException (RuntimeException) -> rollback lệnh trừ ghế ở trên.
        String paymentRef = paymentGateway.charge(customer.getId(), totalAmount);

        Booking booking = new Booking();
        booking.setCustomer(customer);
        booking.setShowtime(showtime);
        booking.setQuantity(quantity);
        booking.setTotalAmount(totalAmount);
        booking.setStatus(CONFIRMED);
        booking.setPaymentRef(paymentRef);
        booking.setCreatedAt(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        bookingRepository.save(booking);
        return BookingResponse.from(booking);
    }

    /** Giá vé × số vé; hạng GOLD giảm 5%, làm tròn xuống tới đồng. */
    static long calculateTotal(long price, int quantity, String memberLevel) {
        long total = price * quantity;
        if (GOLD.equals(memberLevel)) {
            total = total * 95 / 100;
        }
        return total;
    }

    private void reserveSeatsOrThrow(Long showtimeId, int quantity) {
        int updated;
        try {
            updated = showtimeSeatRepository.reserveSeats(showtimeId, quantity);
        } catch (DataIntegrityViolationException e) {
            // Lưới an toàn: ràng buộc CHECK (available_seats >= 0) trong schema.sql chặn số ghế âm.
            updated = 0;
        }
        if (updated == 0) {
            throw new NotEnoughSeatsException(
                    "Suất chiếu id=" + showtimeId + " không còn đủ " + quantity + " ghế");
        }
    }
}
