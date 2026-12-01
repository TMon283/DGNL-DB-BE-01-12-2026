package vn.rikkei.cinemabox.showtime;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShowtimeRepository extends JpaRepository<Showtime, Long> {

    /** Suất chiếu của một phim, nạp sẵn phòng, sắp xếp trong CSDL theo giờ chiếu tăng dần. */
    @Query("""
            SELECT s FROM Showtime s JOIN FETCH s.room
            WHERE s.movie.id = :movieId
            ORDER BY s.startTime ASC, s.id ASC
            """)
    List<Showtime> findByMovieIdWithRoom(@Param("movieId") Long movieId);
}
