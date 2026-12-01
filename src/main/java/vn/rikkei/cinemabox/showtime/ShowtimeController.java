package vn.rikkei.cinemabox.showtime;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.rikkei.cinemabox.movie.MovieService;

import java.util.List;

@RestController
@RequestMapping("/api/movies")
public class ShowtimeController {
    private final ShowtimeService showtimeService;
    private final MovieService movieService;

    public ShowtimeController(ShowtimeService showtimeService, MovieService movieService) {
        this.showtimeService = showtimeService;
        this.movieService = movieService;
    }

    @GetMapping("/{movieId}/showtimes")
    public List<ShowtimeResponse> getShowtimesByMovieId(@PathVariable Long movieId) {
        List<Showtime> showtimes = showtimeService.getShowtimesByMovieId(movieId);
        if (showtimes.isEmpty() && movieService.getById(movieId) != null) {
            return List.of();
        } else if (showtimes.isEmpty()) {
            throw new RuntimeException("Movie not found with id: " + movieId);
        } else {
            return showtimes.stream()
                    .map(showtime -> ShowtimeResponse.from(showtime, showtime.getRoom()))
                    .toList();
        }
    }
}
