package vn.edu.ktx.dms.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.edu.ktx.dms.common.Usernames;
import vn.edu.ktx.dms.domain.AccountRole;
import vn.edu.ktx.dms.domain.AccountStatus;

import java.time.LocalDateTime;

public final class AccountDtos {

    private AccountDtos() {
    }

    public record CreateRequest(
            @NotBlank(message = "Vui lòng nhập tên đăng nhập")
            @jakarta.validation.constraints.Pattern(regexp = Usernames.PATTERN, message = Usernames.MESSAGE)
            @Size(min = 3, max = 50, message = "Tên đăng nhập từ 3 đến 50 ký tự") String username,
            @NotBlank(message = "Vui lòng nhập mật khẩu")
            @Size(min = 6, max = 100, message = "Mật khẩu từ 6 đến 100 ký tự") String password,
            @NotBlank(message = "Vui lòng nhập họ tên")
            @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String fullName,
            @NotNull(message = "Vui lòng chọn vai trò") AccountRole role,
            @jakarta.validation.constraints.Pattern(regexp = "^$|^(0|\\+84)\\d{8,10}$", message = "Số điện thoại không hợp lệ") String phoneNumber,
            @Size(max = 100, message = "Chức vụ tối đa 100 ký tự") String position,
            Long studentId
    ) {
    }

    public record UpdateRequest(
            @NotBlank(message = "Vui lòng nhập họ tên")
            @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String fullName,
            @NotNull(message = "Vui lòng chọn vai trò") AccountRole role,
            @NotNull(message = "Vui lòng chọn trạng thái") AccountStatus status,
            @Size(min = 6, max = 100, message = "Mật khẩu mới từ 6 đến 100 ký tự") String newPassword,
            @jakarta.validation.constraints.Pattern(regexp = "^$|^(0|\\+84)\\d{8,10}$", message = "Số điện thoại không hợp lệ") String phoneNumber,
            @Size(max = 100, message = "Chức vụ tối đa 100 ký tự") String position,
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
            LocalDateTime lastLoginAt,
            String phoneNumber,
            String position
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

    /** Một trang danh sách tài khoản + số lượng theo vai trò / trạng thái (trên toàn bộ kết quả lọc). */
    public record AccountPage(java.util.List<AccountResponse> items, long total, int page, int size,
                              java.util.Map<String, Long> byRole, java.util.Map<String, Long> byStatus) {
    }

    /** Đặt lại mật khẩu: để trống = hệ thống tự sinh mật khẩu tạm. */
    public record ResetPasswordRequest(
            @Size(min = 8, max = 100, message = "Mật khẩu từ 8 đến 100 ký tự")
            @jakarta.validation.constraints.Pattern(regexp = "^$|^(?=.*[A-Za-z])(?=.*\\d).+$", message = "Mật khẩu phải có cả chữ và số")
            String password) {
    }

    /** Mật khẩu mới chỉ trả về đúng một lần cho quản trị viên; hệ thống chỉ lưu bản băm. */
    public record Credential(Long id, String username, String fullName, String password) {
    }

    public enum BulkAction { LOCK, UNLOCK, RESET_PASSWORD }

    /** Thao tác hàng loạt: theo danh sách id đã chọn, hoặc toàn bộ kết quả của bộ lọc (allMatching). */
    public record BulkRequest(
            @NotNull(message = "Vui lòng chọn thao tác") BulkAction action,
            @Size(max = 5000, message = "Tối đa 5000 tài khoản mỗi lần") java.util.List<Long> ids,
            boolean allMatching, AccountRole role, AccountStatus status, String q) {
    }

    public record BulkResult(BulkAction action, int affected, java.util.List<String> skipped, java.util.List<Credential> credentials) {
    }
}
