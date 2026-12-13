package vn.edu.ktx.dms.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import vn.edu.ktx.dms.domain.AccountRole;
import vn.edu.ktx.dms.domain.AccountStatus;

import java.time.LocalDateTime;

public final class AccountDtos {

    private AccountDtos() {
    }

    public record CreateRequest(
            @NotBlank(message = "Vui lòng nhập tên đăng nhập")
            @Size(min = 3, max = 50, message = "Tên đăng nhập từ 3 đến 50 ký tự") String username,
            @NotBlank(message = "Vui lòng nhập mật khẩu")
            @Size(min = 8, max = 100, message = "Mật khẩu từ 8 đến 100 ký tự")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "Mật khẩu phải có cả chữ và số") String password,
            @NotBlank(message = "Vui lòng nhập họ tên")
            @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String fullName,
            @NotNull(message = "Vui lòng chọn vai trò") AccountRole role,
            Long studentId
    ) {
    }

    public record UpdateRequest(
            @NotBlank(message = "Vui lòng nhập họ tên")
            @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String fullName,
            @NotNull(message = "Vui lòng chọn vai trò") AccountRole role,
            @NotNull(message = "Vui lòng chọn trạng thái") AccountStatus status,
            @Pattern(regexp = "^$|^(?=.*[A-Za-z])(?=.*\\d).{8,100}$", message = "Mật khẩu mới từ 8 đến 100 ký tự, có cả chữ và số") String newPassword,
            Long studentId
    ) {
    }

    public record StatusRequest(
            @NotNull(message = "Vui lòng chọn trạng thái (ACTIVE / LOCKED)") AccountStatus status
    ) {
    }

    public record RoleRequest(
            @NotNull(message = "Vui lòng chọn vai trò") AccountRole role
    ) {
    }

    public record AccountResponse(
            Long id,
            String username,
            String fullName,
            AccountRole role,
            AccountStatus status,
            Long studentId,
            String studentCode,
            String studentName,
            LocalDateTime createdAt,
            LocalDateTime lastLoginAt
    ) {
    }

    public record DeleteResult(
            Long id,
            String username,
            boolean deleted,
            AccountStatus status,
            String message
    ) {
    }
}
