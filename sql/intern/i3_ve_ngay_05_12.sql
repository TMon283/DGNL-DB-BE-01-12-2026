-- I3. Vé đã xác nhận của các suất ngày 05/12/2026 (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
SELECT b.id AS booking_id, c.full_name, m.title, s.start_time, b.quantity
FROM bookings AS b
JOIN showtimes AS s ON b.showtime_id = s.id
JOIN movies AS m ON s.movie_id = m.id
JOIN customers AS c ON b.customer_id = c.id
WHERE b.status = 'CONFIRMED'
  AND s.start_time >= '2026-12-05 00:00:00'
  AND s.start_time <  '2026-12-06 00:00:00'
ORDER BY s.start_time ASC, b.id ASC;
