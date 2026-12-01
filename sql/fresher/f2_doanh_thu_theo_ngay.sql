-- F2. Doanh thu theo ngày chiếu (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
SELECT s.start_time AS ngay, COUNT(b.id) AS so_luot_dat, SUM(b.total_amount) AS doanh_thu
FROM bookings AS b
JOIN showtimes AS s ON b.booking_id = s.id
GROUP BY s.start_time
ORDER BY ngay ASC;