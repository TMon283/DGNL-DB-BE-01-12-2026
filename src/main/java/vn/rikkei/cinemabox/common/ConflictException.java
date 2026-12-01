package vn.rikkei.cinemabox.common;

/** Xung đột dữ liệu (ví dụ email trùng). GlobalExceptionHandler chuyển thành 409 CONFLICT. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
