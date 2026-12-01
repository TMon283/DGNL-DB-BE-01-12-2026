package vn.rikkei.cinemabox.showtime;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;
import vn.rikkei.cinemabox.movie.MovieRepository;

@Service
@Transactional(readOnly = true)
public class ShowtimeService {

    private final ShowtimeRepository showtimeRepository;
    private final MovieRepository movieRepository;

    public ShowtimeService(ShowtimeRepository showtimeRepository, MovieRepository movieRepository) {
        this.showtimeRepository = showtimeRepository;
        this.movieRepository = movieRepository;
    }

    /** Phim không tồn tại -> 404; có phim nhưng chưa có suất -> mảng rỗng. */
    public List<ShowtimeResponse> listByMovie(Long movieId) {
        if (!movieRepository.existsById(movieId)) {
            throw new ResourceNotFoundException("Không tìm thấy phim id=" + movieId);
        }
        return showtimeRepository.findByMovieIdWithRoom(movieId).stream()
                .map(ShowtimeResponse::from)
                .toList();
    }
}
