package vn.rikkei.cinemabox.showtime;

public record ShowtimeResponse(
    Long id,
    String roomName,
    String startTime,
    Long price,
    Integer availableSeats
) {
    public static ShowtimeResponse from(Showtime s, Room r) {
        return new ShowtimeResponse(s.getId(), r.getName(), s.getStartTime().toString(), s.getPrice(), s.getAvailableSeats());
    }
}
