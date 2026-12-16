package vn.edu.ktx.dms.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vn.edu.ktx.dms.auth.AccountDtos.*;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.domain.*;
import vn.edu.ktx.dms.repository.*;
import vn.edu.ktx.dms.security.CurrentUser;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final vn.edu.ktx.dms.priority.PriorityRequestService priorityRequests;
    private final AccountRepository accountRepository;
    private final StudentRepository studentRepository;
    private final RoomRegistrationRepository registrationRepository;
    private final RoomAssignmentRepository assignmentRepository;
    private final ContractRepository contractRepository;
    private final ContractHistoryRepository contractHistoryRepository;
    private final UtilityReadingRepository utilityReadingRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final MaintenanceRequestRepository maintenanceRepository;
    private final MaintenanceRequestHistoryRepository maintenanceHistoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;
    private final vn.edu.ktx.dms.notification.NotificationService notifications;
    private final Clock clock;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final vn.edu.ktx.dms.security.AccountRevocations revocations;
    private final vn.edu.ktx.dms.security.LoginAttemptGuard loginGuard;
    private final ApprovalRequestRepository approvalRepository;

    public static final String DEFAULT_STUDENT_PASSWORD = "123456";

    private static final java.security.SecureRandom RANDOM = new java.security.SecureRandom();
    private static final String PW_LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz";
    private static final String PW_DIGITS = "23456789";
    private static final Map<String, String> SORTS = Map.of(
            "username", "a.username ASC",
            "fullName", "a.full_name ASC, a.account_id ASC",
            "newest", "a.created_at DESC, a.account_id DESC",
            "lastLogin", "a.last_login_at IS NULL, a.last_login_at DESC, a.account_id DESC",
            "id", "a.account_id ASC");

    @Transactional(readOnly = true)
    public List<AccountResponse> list(AccountRole role, AccountStatus status, String keyword) {
        Map<Long, Student> studentByAccount = studentRepository.findAllWithAccount().stream()
                .filter(s -> s.getAccount() != null)
                .collect(Collectors.toMap(s -> s.getAccount().getId(), s -> s, (a, b) -> a));
        String q = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        return accountRepository.findAll().stream()
                .sorted(Comparator.comparing(Account::getId))
                .filter(a -> role == null || a.getRole() == role)
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> q.isEmpty()
                        || a.getUsername().toLowerCase(Locale.ROOT).contains(q)
                        || a.getFullName().toLowerCase(Locale.ROOT).contains(q))
                .map(a -> toResponse(a, studentByAccount.get(a.getId())))
                .toList();
    }


    // ---------- Danh sách phân trang (chịu tải hàng nghìn tài khoản: lọc, đếm, cắt trang ngay trong SQL) ----------

    private record Where(String sql, List<Object> args) {
    }

    private static Where where(AccountRole role, AccountStatus status, String keyword) {
        StringBuilder sb = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new java.util.ArrayList<>();
        if (role != null) { sb.append(" AND a.role = ?"); args.add(role.name()); }
        if (status != null) { sb.append(" AND a.status = ?"); args.add(status.name()); }
        if (StringUtils.hasText(keyword)) {
            String like = "%" + keyword.trim().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            sb.append(" AND (LOWER(a.username) LIKE ? OR LOWER(a.full_name) LIKE ? OR LOWER(COALESCE(s.student_code, '')) LIKE ?"
                    + " OR COALESCE(a.phone_number, '') LIKE ?)");
            args.add(like); args.add(like); args.add(like); args.add(like);
        }
        return new Where(sb.toString(), args);
    }

    private static final String FROM = " FROM accounts a LEFT JOIN students s ON s.account_id = a.account_id";

    private static AccountResponse mapRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        long sid = rs.getLong("student_id");
        boolean hasStudent = !rs.wasNull();
        java.sql.Timestamp created = rs.getTimestamp("created_at");
        java.sql.Timestamp last = rs.getTimestamp("last_login_at");
        return new AccountResponse(rs.getLong("account_id"), rs.getString("username"), rs.getString("full_name"),
                AccountRole.valueOf(rs.getString("role")), AccountStatus.valueOf(rs.getString("status")),
                hasStudent ? sid : null, rs.getString("student_code"), rs.getString("student_name"),
                created == null ? null : created.toLocalDateTime(), last == null ? null : last.toLocalDateTime(),
                rs.getString("phone_number"), rs.getString("position"));
    }

    @Transactional(readOnly = true)
    public AccountPage page(AccountRole role, AccountStatus status, String keyword, int offset, int limit, String sort) {
        int lim = Math.max(1, Math.min(limit, 200));
        int off = Math.max(0, offset);
        Where w = where(role, status, keyword);
        String order = SORTS.getOrDefault(sort == null ? "" : sort, SORTS.get("id"));
        List<Object> args = new java.util.ArrayList<>(w.args());
        args.add(lim);
        args.add(off);
        List<AccountResponse> items = jdbc.query("SELECT a.account_id, a.username, a.full_name, a.role, a.status, a.created_at,"
                        + " a.last_login_at, a.phone_number, a.position, s.student_id, s.student_code, s.full_name AS student_name"
                        + FROM + w.sql() + " ORDER BY " + order + " LIMIT ? OFFSET ?",
                (rs, i) -> mapRow(rs), args.toArray());
        // Đếm theo vai trò, trạng thái trên cùng bộ lọc từ khóa (để hiện số trên các nút lọc)
        Where kw = where(null, null, keyword);
        Map<String, Long> byRole = new java.util.TreeMap<>();
        Map<String, Long> byStatus = new java.util.TreeMap<>();
        long[] total = {0};
        jdbc.query("SELECT a.role, a.status, COUNT(*)" + FROM + kw.sql() + " GROUP BY a.role, a.status", rs -> {
            String r = rs.getString(1), st = rs.getString(2);
            long n = rs.getLong(3);
            if (status == null || status.name().equals(st)) byRole.merge(r, n, Long::sum);
            if (role == null || role.name().equals(r)) byStatus.merge(st, n, Long::sum);
            if ((role == null || role.name().equals(r)) && (status == null || status.name().equals(st))) total[0] += n;
        }, kw.args().toArray());
        return new AccountPage(items, total[0], off / lim, lim, byRole, byStatus);
    }

    /** Xuất CSV (mở được bằng Excel) theo bộ lọc hiện tại; không bao giờ chứa mật khẩu. */
    @Transactional(readOnly = true)
    public byte[] exportCsv(AccountRole role, AccountStatus status, String keyword) {
        Where w = where(role, status, keyword);
        StringBuilder sb = new StringBuilder("\uFEFFTên đăng nhập,Họ tên,Vai trò,Trạng thái,Mã SV,Số điện thoại,Chức vụ,Ngày tạo,Đăng nhập gần nhất\n");
        jdbc.query("SELECT a.account_id, a.username, a.full_name, a.role, a.status, a.created_at, a.last_login_at, a.phone_number,"
                + " a.position, s.student_id, s.student_code, s.full_name AS student_name" + FROM + w.sql() + " ORDER BY a.account_id", rs -> {
            AccountResponse a = mapRow(rs);
            sb.append(String.join(",", csv(a.username()), csv(a.fullName()), a.role().name(), a.status().name(), csv(a.studentCode()),
                    csv(a.phoneNumber()), csv(a.position()), csv(a.createdAt() == null ? null : a.createdAt().toString()),
                    csv(a.lastLoginAt() == null ? null : a.lastLoginAt().toString()))).append('\n');
        }, w.args().toArray());
        return sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private static String csv(String v) {
        if (v == null) return "";
        String t = v.matches("^[=+\\-@].*") ? "'" + v : v;   // chặn công thức Excel
        return "\"" + t.replace("\"", "\"\"") + "\"";
    }

    // ---------- Mật khẩu: chỉ lưu bản băm BCrypt, quản trị viên đặt lại chứ không xem được ----------

    static String generatePassword() {
        StringBuilder sb = new StringBuilder();
        String all = PW_LETTERS + PW_DIGITS;
        sb.append(PW_LETTERS.charAt(RANDOM.nextInt(PW_LETTERS.length())));
        sb.append(PW_DIGITS.charAt(RANDOM.nextInt(PW_DIGITS.length())));
        while (sb.length() < 10) sb.append(all.charAt(RANDOM.nextInt(all.length())));
        // xáo trộn để vị trí chữ/số không cố định
        for (int i = sb.length() - 1; i > 0; i--) {
            int j = RANDOM.nextInt(i + 1);
            char c = sb.charAt(i); sb.setCharAt(i, sb.charAt(j)); sb.setCharAt(j, c);
        }
        return sb.toString();
    }

    @Transactional
    public Credential resetPassword(Long id, ResetPasswordRequest req) {
        Account account = load(id);
        if (account.getId().equals(currentUser.get().accountId())) {
            throw BusinessException.badRequest("Đổi mật khẩu của chính bạn ở menu tài khoản → Đổi mật khẩu");
        }
        String pw = req != null && StringUtils.hasText(req.password()) ? req.password() : generatePassword();
        account.setPasswordHash(passwordEncoder.encode(pw));
        revocations.revoke(id);
        notifications.toAccount(id, "PASSWORD_RESET", "Mật khẩu đã được đặt lại",
                "Quản trị viên đã đặt lại mật khẩu tài khoản của bạn. Hãy đổi mật khẩu sau khi đăng nhập.", "dashboard.html");
        return new Credential(id, account.getUsername(), account.getFullName(), pw);
    }

    @Transactional
    public void resetStudentToDefault(Long id) {
        Account account = load(id);
        if (account.getRole() != AccountRole.STUDENT) {
            throw BusinessException.badRequest("Chỉ đặt lại mật khẩu mặc định cho tài khoản sinh viên");
        }
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw BusinessException.badRequest("Tài khoản đang bị khóa, hãy mở khóa trước khi đặt lại mật khẩu");
        }
        account.setPasswordHash(passwordEncoder.encode(DEFAULT_STUDENT_PASSWORD));
        revocations.revoke(id);
        loginGuard.unlock(account.getUsername());
        notifications.toAccount(id, "PASSWORD_RESET", "Mật khẩu đã được đặt lại",
                "Mật khẩu của bạn đã trở về mặc định. Hãy đổi mật khẩu ngay để bảo vệ tài khoản.", "dashboard.html");
    }

    @Transactional
    public BulkResult bulk(BulkRequest req) {
        List<Long> ids;
        if (req.allMatching()) {
            Where w = where(req.role(), req.status(), req.q());
            ids = jdbc.queryForList("SELECT a.account_id" + FROM + w.sql() + " ORDER BY a.account_id", Long.class, w.args().toArray());
        } else {
            ids = req.ids() == null ? List.of() : req.ids().stream().distinct().toList();
        }
        if (ids.isEmpty()) throw BusinessException.badRequest("Chưa chọn tài khoản nào");
        if (ids.size() > 5000) throw BusinessException.badRequest("Tối đa 5000 tài khoản mỗi lần");
        Long self = currentUser.get().accountId();
        List<String> skipped = new java.util.ArrayList<>();
        Map<Long, Account> accounts = accountRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Account::getId, a -> a));
        List<Account> targets = new java.util.ArrayList<>();
        for (Long id : ids) {
            Account a = accounts.get(id);
            if (a == null) { skipped.add("#" + id + ": không tồn tại"); continue; }
            if (a.getId().equals(self)) { skipped.add(a.getUsername() + ": tài khoản của chính bạn"); continue; }
            targets.add(a);
        }
        List<Credential> credentials = new java.util.ArrayList<>();
        switch (req.action()) {
            case LOCK, UNLOCK -> {
                AccountStatus to = req.action() == BulkAction.LOCK ? AccountStatus.LOCKED : AccountStatus.ACTIVE;
                for (Account a : targets) {
                    a.setStatus(to);
                    if (to == AccountStatus.LOCKED) revocations.revoke(a.getId());
                }
            }
            case RESET_PASSWORD -> {
                // BCrypt chậm có chủ đích (~70ms/lần): băm song song để 1–2 nghìn tài khoản xong trong vài giây
                List<String> passwords = targets.stream().map(a -> generatePassword()).toList();
                List<String> hashes = passwords.parallelStream().map(passwordEncoder::encode).toList();
                for (int i = 0; i < targets.size(); i++) {
                    Account a = targets.get(i);
                    a.setPasswordHash(hashes.get(i));
                    revocations.revoke(a.getId());
                    credentials.add(new Credential(a.getId(), a.getUsername(), a.getFullName(), passwords.get(i)));
                }
            }
        }
        return new BulkResult(req.action(), targets.size(), skipped, credentials);
    }

    @Transactional(readOnly = true)
    public AccountResponse get(Long id) {
        Account account = load(id);
        Student student = studentRepository.findByAccountId(id).orElse(null);
        return toResponse(account, student);
    }

    @Transactional
    public AccountResponse create(CreateRequest req) {
        String username = req.username().trim();
        if (accountRepository.existsByUsernameIgnoreCase(username)) {
            throw BusinessException.conflict("Tên đăng nhập " + username + " đã tồn tại");
        }
        if (req.studentId() != null && req.role() != AccountRole.STUDENT) {
            throw BusinessException.badRequest("Chỉ tài khoản vai trò STUDENT mới được liên kết với hồ sơ sinh viên");
        }

        Account account = new Account();
        account.setUsername(username);
        account.setPasswordHash(passwordEncoder.encode(req.password()));
        account.setFullName(req.fullName().trim());
        account.setRole(req.role());
        account.setPhoneNumber(blank(req.phoneNumber()));
        account.setPosition(blank(req.position()));
        account.setStatus(AccountStatus.ACTIVE);
        account.setCreatedAt(LocalDateTime.now(clock));
        accountRepository.save(account);

        Student linked = null;
        if (req.studentId() != null) {
            linked = linkStudent(account, req.studentId());
        }
        return toResponse(account, linked);
    }

    @Transactional
    public AccountResponse update(Long id, UpdateRequest req) {
        Account account = load(id);
        boolean isSelf = account.getId().equals(currentUser.get().accountId());
        if (isSelf && req.status() == AccountStatus.LOCKED) {
            throw BusinessException.badRequest("Không thể tự khóa tài khoản của chính mình");
        }
        if (isSelf && req.role() != account.getRole()) {
            throw BusinessException.badRequest("Không thể tự thay đổi vai trò của chính mình");
        }
        if (req.studentId() != null && req.role() != AccountRole.STUDENT) {
            throw BusinessException.badRequest("Chỉ tài khoản vai trò STUDENT mới được liên kết với hồ sơ sinh viên");
        }

        if (account.getRole() != req.role() || (req.status() == AccountStatus.LOCKED && account.getStatus() != AccountStatus.LOCKED)
                || StringUtils.hasText(req.newPassword())) {
            revocations.revoke(id);
        }
        account.setFullName(req.fullName().trim());
        account.setRole(req.role());
        account.setStatus(req.status());
        account.setPhoneNumber(blank(req.phoneNumber()));
        account.setPosition(blank(req.position()));
        if (StringUtils.hasText(req.newPassword())) {
            account.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        }

        Student existingLink = studentRepository.findByAccountId(id).orElse(null);
        Student linked = existingLink;
        if (req.role() != AccountRole.STUDENT) {
            if (existingLink != null) {
                existingLink.setAccount(null);
                linked = null;
            }
        } else if (req.studentId() == null) {
            if (existingLink != null) {
                existingLink.setAccount(null);
                linked = null;
            }
        } else if (existingLink == null || !existingLink.getId().equals(req.studentId())) {
            if (existingLink != null) {
                existingLink.setAccount(null);
                studentRepository.flush();
            }
            linked = linkStudent(account, req.studentId());
        }

        return toResponse(account, linked);
    }

    @Transactional
    public AccountResponse changeStatus(Long id, AccountStatus status) {
        Account account = load(id);
        if (account.getId().equals(currentUser.get().accountId()) && status == AccountStatus.LOCKED) {
            throw BusinessException.badRequest("Không thể tự khóa tài khoản của chính mình");
        }
        account.setStatus(status);
        if (status == AccountStatus.LOCKED) revocations.revoke(id);
        return toResponse(account, studentRepository.findByAccountId(id).orElse(null));
    }

    @Transactional
    public AccountResponse changeRole(Long id, AccountRole role) {
        Account account = load(id);
        if (account.getId().equals(currentUser.get().accountId())) {
            throw BusinessException.badRequest("Không thể tự thay đổi vai trò của chính mình");
        }
        if (role != AccountRole.STUDENT) {
            studentRepository.findByAccountId(id).ifPresent(s -> s.setAccount(null));
        }
        if (account.getRole() != role) revocations.revoke(id);
        account.setRole(role);
        return toResponse(account, studentRepository.findByAccountId(id).orElse(null));
    }

    @Transactional
    public DeleteResult delete(Long id) {
        Account account = load(id);
        if (account.getId().equals(currentUser.get().accountId())) {
            throw BusinessException.badRequest("Không thể xóa tài khoản của chính mình");
        }
        if (hasReferences(id)) {
            account.setStatus(AccountStatus.LOCKED);
            revocations.revoke(id);
            return new DeleteResult(account.getId(), account.getUsername(), false, AccountStatus.LOCKED,
                    "Tài khoản đã phát sinh dữ liệu nghiệp vụ nên không xóa vĩnh viễn mà chuyển sang trạng thái khóa (LOCKED)");
        }
        revocations.revoke(id);
        notifications.deleteForAccount(id);
        accountRepository.delete(account);
        return new DeleteResult(id, account.getUsername(), true, null, "Đã xóa tài khoản thành công");
    }

    private Student linkStudent(Account account, Long studentId) {
        Student student = studentRepository.findByIdForUpdate(studentId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy sinh viên"));
        if (student.getAccount() != null && !student.getAccount().getId().equals(account.getId())) {
            throw BusinessException.conflict("Sinh viên " + student.getStudentCode() + " đã được liên kết với tài khoản khác");
        }
        student.setAccount(account);
        return student;
    }

    private boolean hasReferences(Long accountId) {
        return studentRepository.existsByAccountId(accountId)
                || registrationRepository.existsByReviewedById(accountId)
                || assignmentRepository.existsByAssignedById(accountId)
                || contractRepository.existsByCreatedById(accountId)
                || contractHistoryRepository.existsByChangedById(accountId)
                || utilityReadingRepository.existsByRecordedById(accountId)
                || invoiceRepository.existsByCreatedById(accountId)
                || paymentRepository.existsByRecordedById(accountId)
                || maintenanceRepository.existsByAssignedToId(accountId)
                || maintenanceHistoryRepository.existsByUpdatedById(accountId)
                || approvalRepository.existsByRequestedById(accountId)
                || priorityRequests.handledBy(accountId);
    }

    private static String blank(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }

    private Account load(Long id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy tài khoản"));
    }

    private AccountResponse toResponse(Account a, Student s) {
        return new AccountResponse(
                a.getId(), a.getUsername(), a.getFullName(), a.getRole(), a.getStatus(),
                s == null ? null : s.getId(),
                s == null ? null : s.getStudentCode(),
                s == null ? null : s.getFullName(),
                a.getCreatedAt(), a.getLastLoginAt(), a.getPhoneNumber(), a.getPosition());
    }
}
