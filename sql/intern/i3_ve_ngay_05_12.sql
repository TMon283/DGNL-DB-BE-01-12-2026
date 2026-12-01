-- I3. Vé đã xác nhận của các suất ngày 05/12/2026 (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
SELECT b.booking_id, c.full_name ,m.title, s.start_time, COUNT(*) AS quantity
FROM bookings AS b
JOIN showtimes AS s ON b.showtime_id = s.id
JOIN movies AS m ON s.movie_id = m.id
JOIN customers AS c ON b.customer_id = c.id
WHERE b.status = 'CONFIRMED' AND s.start_time BETWEEN '2023-12-05 00:00:00' AND '2023-12-05 23:59:59'
GROUP BY b.booking_id, c.full_name, m.title, s.start_time
ORDER BY s.start_time ASC, s.start_time = b.booking_id ASC;