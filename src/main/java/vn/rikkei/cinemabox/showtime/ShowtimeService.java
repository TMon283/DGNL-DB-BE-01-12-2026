package vn.rikkei.cinemabox.showtime;

import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Service
public class ShowtimeService {
    private final ShowtimeRepository showtimeRepository;

    public ShowtimeService(ShowtimeRepository showtimeRepository) {
        this.showtimeRepository = showtimeRepository;
    }

    public List<Showtime> getShowtimesByMovieId(Long movieId) {
        return Collections.singletonList(showtimeRepository.findShowtimesByMovieId(movieId));
    }
}
