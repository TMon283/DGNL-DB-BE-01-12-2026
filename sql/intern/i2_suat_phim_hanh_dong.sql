-- I2. Suất chiếu phim hành động từ 04/12 đến 06/12 (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
SELECT m.title, r.room AS room_name, s.start_time
FROM showtimes AS s
JOIN movies AS m ON s.movie_id = m.id
JOIN rooms AS r ON s.room_id = r.id
WHERE m.genre = 'Action' AND s.start_time BETWEEN '2023-12-04 00:00:00' AND '2023-12-06 23:59:59'
ORDER BY s.start_time ASC, room_name ASC;