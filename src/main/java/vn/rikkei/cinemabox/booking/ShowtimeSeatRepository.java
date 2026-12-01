package vn.rikkei.cinemabox.booking;

import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.rikkei.cinemabox.showtime.Showtime;

/**
 * Truy cập suất chiếu dành riêng cho nghiệp vụ đặt vé.
 * Trừ ghế bằng một câu UPDATE có điều kiện để chống bán vượt khi nhiều request chạy song song.
 */
public interface ShowtimeSeatRepository extends Repository<Showtime, Long> {

    Optional<Showtime> findById(Long id);

    /**
     * Trừ ghế nguyên tử: chỉ trừ khi còn đủ ghế. CSDL khoá dòng suất chiếu đến hết transaction,
     * request khác vào cùng suất phải chờ rồi đánh giá lại điều kiện trên giá trị mới nhất.
     *
     * @return 1 nếu đã trừ ghế, 0 nếu không còn đủ ghế
     */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Showtime s SET s.availableSeats = s.availableSeats - :qty "
            + "WHERE s.id = :id AND s.availableSeats >= :qty")
    int reserveSeats(@Param("id") Long id, @Param("qty") int qty);
}
