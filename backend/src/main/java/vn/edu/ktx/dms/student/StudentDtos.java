package vn.edu.ktx.dms.student;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import vn.edu.ktx.dms.common.Usernames;
import vn.edu.ktx.dms.domain.StudentStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class StudentDtos {

    private StudentDtos() {
    }

    /** Sinh viên tự đăng ký tài khoản (không cần đăng nhập). */
    public record SignUpRequest(
            @NotBlank(message = "Vui lòng nhập mã sinh viên")
            @Pattern(regexp = "^[A-Za-z0-9]{3,20}$", message = "Mã sinh viên chỉ gồm chữ và số, 3–20 ký tự") String studentCode,
            @NotBlank(message = "Vui lòng nhập họ tên")
            @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String fullName,
            @NotNull(message = "Vui lòng nhập ngày sinh")
            @Past(message = "Ngày sinh phải là ngày trong quá khứ") LocalDate dateOfBirth,
            @Size(max = 10) String gender,
            @Pattern(regexp = "^$|^(0|\\+84)\\d{8,10}$", message = "Số điện thoại không hợp lệ")
            @Size(max = 20) String phoneNumber,
            @NotBlank(message = "Vui lòng nhập email")
            @Email(message = "Email không hợp lệ") @Size(max = 100) String email,
            @Size(max = 50) String className,
            @Size(max = 100) String faculty,
            @NotBlank(message = "Vui lòng nhập tên đăng nhập")
            @Pattern(regexp = Usernames.PATTERN, message = Usernames.MESSAGE)
            @Size(min = 4, max = 50, message = "Tên đăng nhập từ 4 đến 50 ký tự") String username,
            @NotBlank(message = "Vui lòng nhập mật khẩu")
            @Size(min = 8, max = 100, message = "Mật khẩu từ 8 đến 100 ký tự")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "Mật khẩu phải có cả chữ và số") String password
    ) {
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
            @Size(max = 255, message = "Quê quán tối đa 255 ký tự") String hometown,
            @Size(max = 50, message = "Dân tộc tối đa 50 ký tự") String ethnicity,
            @Pattern(regexp = "^$|^\\d{9}$|^\\d{12}$", message = "Số CMND/CCCD gồm 9 hoặc 12 chữ số") String idNumber,
            vn.edu.ktx.dms.domain.PriorityGroup priorityGroup,
            Boolean createAccount,
            @Pattern(regexp = Usernames.PATTERN, message = Usernames.MESSAGE)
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
            @Size(max = 255, message = "Quê quán tối đa 255 ký tự") String hometown,
            @Size(max = 50, message = "Dân tộc tối đa 50 ký tự") String ethnicity,
            @Pattern(regexp = "^$|^\\d{9}$|^\\d{12}$", message = "Số CMND/CCCD gồm 9 hoặc 12 chữ số") String idNumber,
            vn.edu.ktx.dms.domain.PriorityGroup priorityGroup,
            StudentStatus status
    ) {
    }

    public record SelfUpdateRequest(
            @Pattern(regexp = "^$|^(0|\\+84)\\d{8,10}$", message = "Số điện thoại không hợp lệ")
            @Size(max = 20) String phoneNumber,
            @Email(message = "Email không hợp lệ") @Size(max = 100) String email,
            @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự") String address,
            @Size(max = 255, message = "Quê quán tối đa 255 ký tự") String hometown,
            @Size(max = 50, message = "Dân tộc tối đa 50 ký tự") String ethnicity,
            @Pattern(regexp = "^$|^\\d{9}$|^\\d{12}$", message = "Số CMND/CCCD gồm 9 hoặc 12 chữ số") String idNumber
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
            String hometown,
            String ethnicity,
            String idNumber,
            vn.edu.ktx.dms.domain.PriorityGroup priorityGroup,
            String priorityLabel,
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
