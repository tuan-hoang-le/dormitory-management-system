package vn.edu.ktx.dms.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.security.AccountPrincipal;
import vn.edu.ktx.dms.security.CurrentUser;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Thông báo cho từng cá nhân. Được gọi ngay trong giao dịch của nghiệp vụ gốc, nên nếu nghiệp vụ
 * bị hoàn tác (ví dụ duyệt đề xuất thất bại) thì thông báo cũng không được tạo.
 * Người thực hiện thao tác không nhận thông báo về chính hành động của mình.
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final JdbcTemplate jdbc;
    private final CurrentUser currentUser;
    private final Clock clock;

    public record NotificationResponse(Long id, String type, String title, String message, String link,
                                       boolean read, LocalDateTime createdAt) {
    }

    public record NotificationList(long unread, List<NotificationResponse> items) {
    }

    // ---------- Gửi ----------

    public void toAccounts(Collection<Long> accountIds, String type, String title, String message, String link) {
        Long actor = actorId();
        Set<Long> targets = new LinkedHashSet<>();
        for (Long id : accountIds) if (id != null && !id.equals(actor)) targets.add(id);
        if (targets.isEmpty()) return;
        Timestamp now = Timestamp.valueOf(LocalDateTime.now(clock));
        String t = cut(title, 200), m = cut(message, 500), l = cut(link, 255);
        jdbc.batchUpdate("INSERT INTO notifications (account_id, type, title, message, link, is_read, created_at) VALUES (?, ?, ?, ?, ?, FALSE, ?)",
                targets.stream().map(id -> new Object[]{id, type, t, m, l, now}).toList());
    }

    public void toAccount(Long accountId, String type, String title, String message, String link) {
        if (accountId != null) toAccounts(List.of(accountId), type, title, message, link);
    }

    /** Gửi cho tài khoản liên kết với hồ sơ sinh viên (nếu sinh viên đã có tài khoản). */
    public void toStudent(Long studentId, String type, String title, String message, String link) {
        toAccounts(jdbc.queryForList("SELECT account_id FROM students WHERE student_id = ? AND account_id IS NOT NULL",
                Long.class, studentId), type, title, message, link);
    }

    public record StudentMessage(Long studentId, String message, String link) {
    }

    public void toStudents(String type, String title, Collection<StudentMessage> messages) {
        if (messages.isEmpty()) return;
        Map<Long, Long> accountByStudent = new HashMap<>();
        jdbc.query("SELECT student_id, account_id FROM students WHERE account_id IS NOT NULL",
                rs -> {
                    accountByStudent.put(rs.getLong(1), rs.getLong(2));
                });
        Long actor = actorId();
        Timestamp now = Timestamp.valueOf(LocalDateTime.now(clock));
        String t = cut(title, 200);
        List<Object[]> rows = new ArrayList<>();
        for (StudentMessage m : messages) {
            Long accountId = accountByStudent.get(m.studentId());
            if (accountId == null || accountId.equals(actor)) continue;
            rows.add(new Object[]{accountId, type, t, cut(m.message(), 500), cut(m.link(), 255), now});
        }
        if (rows.isEmpty()) return;
        jdbc.batchUpdate("INSERT INTO notifications (account_id, type, title, message, link, is_read, created_at) VALUES (?, ?, ?, ?, ?, FALSE, ?)", rows);
    }

    public void toAdmins(String type, String title, String message, String link) {
        toAccounts(jdbc.queryForList("SELECT account_id FROM accounts WHERE role = 'ADMIN' AND status = 'ACTIVE'", Long.class),
                type, title, message, link);
    }

    /**
     * Gửi cho nhân viên phụ trách tòa (nhân viên chưa được giao tòa nào = phụ trách tất cả) và toàn bộ quản trị viên.
     * {@code building == null}: mọi nhân viên.
     */
    public void toBuildingTeam(String building, String type, String title, String message, String link) {
        String sql = """
                SELECT a.account_id FROM accounts a
                WHERE a.status = 'ACTIVE' AND (a.role = 'ADMIN' OR (a.role = 'STAFF' AND %s))
                ORDER BY a.account_id""";
        List<Long> ids = building == null
                ? jdbc.queryForList(sql.formatted("1 = 1"), Long.class)
                : jdbc.queryForList(sql.formatted("""
                (NOT EXISTS (SELECT 1 FROM staff_buildings sb WHERE sb.account_id = a.account_id)
                 OR EXISTS (SELECT 1 FROM staff_buildings sb WHERE sb.account_id = a.account_id AND sb.building = ?))"""),
                Long.class, building);
        toAccounts(ids, type, title, message, link);
    }

    /** Xóa thông báo của tài khoản trước khi xóa vĩnh viễn tài khoản đó. */
    public void deleteForAccount(Long accountId) {
        jdbc.update("DELETE FROM notifications WHERE account_id = ?", accountId);
    }

    // ---------- Đọc (của chính mình) ----------

    @Transactional(readOnly = true)
    public NotificationList mine(int limit) {
        Long me = currentUser.get().accountId();
        int size = Math.max(1, Math.min(limit, 100));
        List<NotificationResponse> items = jdbc.query("""
                SELECT notification_id, type, title, message, link, is_read, created_at FROM notifications
                WHERE account_id = ? ORDER BY created_at DESC, notification_id DESC LIMIT ?""",
                (rs, i) -> new NotificationResponse(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getBoolean(6), rs.getTimestamp(7).toLocalDateTime()), me, size);
        return new NotificationList(unreadCount(), items);
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE account_id = ? AND is_read = FALSE",
                Long.class, currentUser.get().accountId());
        return n == null ? 0 : n;
    }

    @Transactional
    public void markRead(Long id) {
        int n = jdbc.update("UPDATE notifications SET is_read = TRUE WHERE notification_id = ? AND account_id = ?",
                id, currentUser.get().accountId());
        if (n == 0) throw BusinessException.notFound("Không tìm thấy thông báo");
    }

    @Transactional
    public int markAllRead() {
        return jdbc.update("UPDATE notifications SET is_read = TRUE WHERE account_id = ? AND is_read = FALSE",
                currentUser.get().accountId());
    }

    private static Long actorId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof AccountPrincipal p ? p.accountId() : null;
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
