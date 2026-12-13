package vn.edu.ktx.dms.auth;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.auth.AccountDtos.*;
import vn.edu.ktx.dms.domain.AccountRole;
import vn.edu.ktx.dms.domain.AccountStatus;

import java.util.List;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AccountController {

    private final AccountService accountService;
    private final vn.edu.ktx.dms.security.StaffScope staffScope;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final vn.edu.ktx.dms.notification.NotificationService notifications;

    public record BuildingsRequest(java.util.List<
            @jakarta.validation.constraints.Pattern(regexp = "^[A-Za-z0-9]{1,20}$", message = "Tên tòa chỉ gồm chữ và số") String> buildings) {
    }

    /** Khu phụ trách của mọi nhân viên: accountId -> danh sách tòa (không có = phụ trách tất cả). */
    @GetMapping("/staff-buildings")
    public java.util.Map<Long, java.util.List<String>> staffBuildings() {
        java.util.Map<Long, java.util.List<String>> result = new java.util.TreeMap<>();
        jdbc.query("SELECT account_id, building FROM staff_buildings ORDER BY account_id, building",
                rs -> { result.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>()).add(rs.getString(2)); });
        return result;
    }

    /** Các tòa hiện có (lấy từ danh sách phòng), để chọn khi giao khu. */
    @GetMapping("/buildings")
    public java.util.List<String> buildings() {
        return jdbc.queryForList("SELECT DISTINCT building FROM rooms ORDER BY building", String.class);
    }

    @PutMapping("/{id}/buildings")
    @org.springframework.transaction.annotation.Transactional
    public java.util.Set<String> assignBuildings(@PathVariable Long id, @Valid @RequestBody BuildingsRequest req) {
        AccountResponse account = accountService.get(id);
        if (account.role() != AccountRole.STAFF) {
            throw vn.edu.ktx.dms.common.BusinessException.badRequest("Chỉ giao khu phụ trách cho tài khoản nhân viên");
        }
        java.util.Set<String> before = staffScope.buildingsOf(id);
        staffScope.assign(id, req.buildings());
        java.util.Set<String> after = staffScope.buildingsOf(id);
        if (!java.util.Objects.equals(before, after)) {
            notifications.toAccount(id, "STAFF_BUILDINGS", "Khu phụ trách của bạn đã thay đổi",
                    after == null ? "Bạn phụ trách tất cả các tòa" : "Bạn phụ trách tòa " + String.join(", ", after),
                    "dashboard.html");
        }
        return after;
    }

    @GetMapping
    public List<AccountResponse> list(@RequestParam(required = false) AccountRole role,
                                      @RequestParam(required = false) AccountStatus status,
                                      @RequestParam(required = false) String q) {
        return accountService.list(role, status, q);
    }

    /** Danh sách phân trang cho bảng cuộn vô hạn: offset + limit (tối đa 200 dòng mỗi lần). */
    @GetMapping("/page")
    public AccountPage page(@RequestParam(required = false) AccountRole role,
                            @RequestParam(required = false) AccountStatus status,
                            @RequestParam(required = false) String q,
                            @RequestParam(defaultValue = "0") int offset,
                            @RequestParam(defaultValue = "40") int limit,
                            @RequestParam(defaultValue = "id") String sort) {
        return accountService.page(role, status, q, offset, limit, sort);
    }

    @GetMapping("/export")
    public org.springframework.http.ResponseEntity<byte[]> export(@RequestParam(required = false) AccountRole role,
                                                                 @RequestParam(required = false) AccountStatus status,
                                                                 @RequestParam(required = false) String q) {
        return org.springframework.http.ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"tai-khoan.csv\"")
                .contentType(new org.springframework.http.MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .body(accountService.exportCsv(role, status, q));
    }

    @PostMapping("/{id}/reset-password")
    public Credential resetPassword(@PathVariable Long id, @Valid @RequestBody(required = false) ResetPasswordRequest req) {
        return accountService.resetPassword(id, req);
    }

    @PostMapping("/bulk")
    public BulkResult bulk(@Valid @RequestBody BulkRequest req) {
        return accountService.bulk(req);
    }

    @GetMapping("/{id}")
    public AccountResponse get(@PathVariable Long id) {
        return accountService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse create(@Valid @RequestBody CreateRequest req) {
        return accountService.create(req);
    }

    @PutMapping("/{id}")
    public AccountResponse update(@PathVariable Long id, @Valid @RequestBody UpdateRequest req) {
        return accountService.update(id, req);
    }

    @PostMapping("/{id}/status")
    public AccountResponse changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        return accountService.changeStatus(id, req.status());
    }

    @PostMapping("/{id}/role")
    public AccountResponse changeRole(@PathVariable Long id, @Valid @RequestBody RoleRequest req) {
        return accountService.changeRole(id, req.role());
    }

    @DeleteMapping("/{id}")
    public DeleteResult delete(@PathVariable Long id) {
        return accountService.delete(id);
    }
}
