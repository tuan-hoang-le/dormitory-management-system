package vn.edu.ktx.dms.student;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import vn.edu.ktx.dms.domain.StudentStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class StudentDtos {

    private StudentDtos() {
    }

    public record CreateRequest(
            @NotBlank(message = "Vui lòng nhập mã sinh viên")
            @Size(max = 20, message = "Mã sinh viên tối đa 20 ký tự") String studentCode,
            @NotBlank(message = "Vui lòng nhập họ tên sinh viên")
            @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String fullName,
            @Past(message = "Ngày sinh phải là ngày trong quá khứ") LocalDate dateOfBirth,
            @Size(max = 10, message = "Giới tính tối đa 10 ký tự") String gender,
            @Pattern(regexp = "^$|^(0|\\+84)\\d{8,10}$", message = "Số điện thoại không hợp lệ")
            @Size(max = 20) String phoneNumber,
            @Email(message = "Email không hợp lệ") @Size(max = 100) String email,
            @Size(max = 50, message = "Tên lớp tối đa 50 ký tự") String className,
            @Size(max = 100, message = "Tên khoa tối đa 100 ký tự") String faculty,
            @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự") String address,
            Boolean createAccount,
            @Size(max = 50, message = "Tên đăng nhập tối đa 50 ký tự") String username,
            @Size(min = 6, max = 100, message = "Mật khẩu từ 6 đến 100 ký tự") String password
    ) {
    }

    public record UpdateRequest(
            @Size(max = 20, message = "Mã sinh viên tối đa 20 ký tự") String studentCode,
            @NotBlank(message = "Vui lòng nhập họ tên sinh viên")
            @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String fullName,
            @Past(message = "Ngày sinh phải là ngày trong quá khứ") LocalDate dateOfBirth,
            @Size(max = 10, message = "Giới tính tối đa 10 ký tự") String gender,
            @Pattern(regexp = "^$|^(0|\\+84)\\d{8,10}$", message = "Số điện thoại không hợp lệ")
            @Size(max = 20) String phoneNumber,
            @Email(message = "Email không hợp lệ") @Size(max = 100) String email,
            @Size(max = 50, message = "Tên lớp tối đa 50 ký tự") String className,
            @Size(max = 100, message = "Tên khoa tối đa 100 ký tự") String faculty,
            @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự") String address,
            StudentStatus status
    ) {
    }

    public record SelfUpdateRequest(
            @Pattern(regexp = "^$|^(0|\\+84)\\d{8,10}$", message = "Số điện thoại không hợp lệ")
            @Size(max = 20) String phoneNumber,
            @Email(message = "Email không hợp lệ") @Size(max = 100) String email,
            @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự") String address
    ) {
    }

    public record StudentResponse(
            Long id,
            String studentCode,
            String fullName,
            LocalDate dateOfBirth,
            String gender,
            String phoneNumber,
            String email,
            String className,
            String faculty,
            String address,
            StudentStatus status,
            Long accountId,
            String username,
            boolean residing,
            Long roomId,
            String roomCode,
            String roomName,
            LocalDate checkInDate,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }

    public record DeleteResult(
            Long id,
            String studentCode,
            boolean deleted,
            StudentStatus status,
            String message
    ) {
    }
}
