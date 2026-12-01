-- F3. Phòng có nhiều suất chiếu (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
SELECT r.room AS room_name, COUNT(s.id) AS so_suat, SUM(s.available_seats) AS tong_ghe_trong
FROM showtimes AS s
JOIN rooms AS r ON s.room_id = r.id
GROUP BY r.room
HAVING COUNT(s.id) > 1
ORDER BY so_suat DESC, room_name ASC;