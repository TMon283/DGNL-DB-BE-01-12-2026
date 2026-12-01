package vn.rikkei.cinemabox.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body của POST /api/customers. */
public record CustomerCreateRequest(
        @NotBlank(message = "fullName không được rỗng")
        @Size(max = 100, message = "fullName tối đa 100 ký tự")
        String fullName,

        @NotBlank(message = "email là bắt buộc")
        @Size(max = 150, message = "email tối đa 150 ký tự")
        @Email(regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", message = "email không đúng định dạng")
        String email,

        @Pattern(regexp = "^0[35789]\\d{8}$",
                message = "phone phải gồm 10 chữ số, bắt đầu bằng 03, 05, 07, 08 hoặc 09")
        String phone,

        @Pattern(regexp = "^(STANDARD|GOLD)$", message = "memberLevel chỉ nhận STANDARD hoặc GOLD")
        String memberLevel) {
}
