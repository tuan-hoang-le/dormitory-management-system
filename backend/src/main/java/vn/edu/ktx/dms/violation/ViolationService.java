package vn.edu.ktx.dms.violation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.notification.NotificationService;
import vn.edu.ktx.dms.security.AccountPrincipal;
import vn.edu.ktx.dms.security.CurrentUser;
import vn.edu.ktx.dms.security.StaffScope;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Quản lý vi phạm nội quy: nhân viên ghi nhận, cập nhật, đánh dấu đã xử lý (trong tòa mình phụ trách);
 * sinh viên tra cứu vi phạm của chính mình; quản trị viên theo dõi toàn bộ.
 */
@Service
@RequiredArgsConstructor
public class ViolationService {

    public record ViolationRequest(@NotNull(message = "Vui lòng chọn sinh viên") Long studentId,
                                   @NotNull(message = "Vui lòng nhập ngày vi phạm")
                                   @PastOrPresent(message = "Ngày vi phạm không được ở tương lai") LocalDate violationDate,
                                   @NotBlank(message = "Vui lòng nhập nội quy vi phạm") @Size(max = 200) String ruleViolated,
                                   @Size(max = 1000) String description,
                                   @Size(max = 255) String penalty) {
    }

    public record ResolveRequest(@Size(max = 1000) String note) {
    }

    public record ViolationResponse(Long id, String violationCode, Long studentId, String studentCode, String studentName,
                                    String roomCode, LocalDate violationDate, String ruleViolated, String description,
                                    String penalty, String status, String recordedBy, String resolvedBy,
                                    String resolutionNote, LocalDateTime resolvedAt, LocalDateTime createdAt) {
    }

    private static final DateTimeFormatter CODE_DATE = DateTimeFormatter.ofPattern("yyMMdd");
    private static final String SELECT = """
            SELECT v.violation_id, v.violation_code, s.student_id, s.student_code, s.full_name,
                   (SELECT r.room_code FROM room_assignments a JOIN rooms r ON r.room_id = a.room_id
                     WHERE a.student_id = s.student_id AND a.status = 'ACTIVE' ORDER BY a.start_date DESC LIMIT 1),
                   v.violation_date, v.rule_violated, v.description, v.penalty, v.status, ra.full_name, rb.full_name,
                   v.resolution_note, v.resolved_at, v.created_at
            FROM violations v
            JOIN students s ON s.student_id = v.student_id
            JOIN accounts ra ON ra.account_id = v.recorded_by
            LEFT JOIN accounts rb ON rb.account_id = v.resolved_by
            """;

    private final JdbcTemplate jdbc;
    private final CurrentUser currentUser;
    private final StaffScope staffScope;
    private final NotificationService notifications;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<ViolationResponse> list(String status, String keyword) {
        AccountPrincipal user = currentUser.get();
        List<ViolationResponse> rows = user.isStudent()
                ? query(SELECT + " WHERE v.student_id = ? ORDER BY v.violation_date DESC, v.violation_id DESC", currentUser.requireStudentId())
                : query(SELECT + " ORDER BY CASE WHEN v.status = 'PENDING' THEN 0 ELSE 1 END, v.violation_date DESC, v.violation_id DESC");
        Set<String> scope = staffScope.buildings();
        Map<Long, String> byStudent = scope == null ? Map.of() : staffScope.buildingByStudent();
        String q = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        return rows.stream()
                .filter(v -> StaffScope.allowsStudent(scope, byStudent, v.studentId()))
                .filter(v -> !StringUtils.hasText(status) || v.status().equals(status))
                .filter(v -> q.isEmpty() || v.studentCode().toLowerCase(Locale.ROOT).contains(q)
                        || v.studentName().toLowerCase(Locale.ROOT).contains(q)
                        || v.violationCode().toLowerCase(Locale.ROOT).contains(q)
                        || v.ruleViolated().toLowerCase(Locale.ROOT).contains(q))
                .toList();
    }

    @Transactional
    public ViolationResponse create(ViolationRequest req) {
        requireActiveStudent(req.studentId());
        staffScope.requireStudent(req.studentId());
        LocalDateTime now = LocalDateTime.now(clock);
        String code = nextCode(req.violationDate());
        jdbc.update("""
                INSERT INTO violations (violation_code, student_id, violation_date, rule_violated, description, penalty, status, recorded_by, created_at)
                VALUES (?, ?, ?, ?, ?, ?, 'PENDING', ?, ?)""",
                code, req.studentId(), Date.valueOf(req.violationDate()), req.ruleViolated().trim(), clean(req.description()),
                clean(req.penalty()), currentUser.get().accountId(), Timestamp.valueOf(now));
        ViolationResponse v = byCode(code);
        notifications.toStudent(v.studentId(), "VIOLATION_NEW", "Bạn có một vi phạm nội quy",
                v.ruleViolated() + " (" + v.violationDate() + ")" + (v.penalty() == null ? "" : ". Hình thức xử lý: " + v.penalty()),
                "violations.html?id=" + v.id());
        return v;
    }

    @Transactional
    public ViolationResponse update(Long id, ViolationRequest req) {
        ViolationResponse v = loadPending(id);
        if (!v.studentId().equals(req.studentId())) throw BusinessException.badRequest("Không được đổi sinh viên của biên bản vi phạm");
        jdbc.update("UPDATE violations SET violation_date = ?, rule_violated = ?, description = ?, penalty = ? WHERE violation_id = ?",
                Date.valueOf(req.violationDate()), req.ruleViolated().trim(), clean(req.description()), clean(req.penalty()), id);
        return get(id);
    }

    @Transactional
    public ViolationResponse resolve(Long id, ResolveRequest req) {
        ViolationResponse v = loadPending(id);
        String note = req == null ? null : clean(req.note());
        jdbc.update("UPDATE violations SET status = 'RESOLVED', resolved_by = ?, resolution_note = ?, resolved_at = ? WHERE violation_id = ?",
                currentUser.get().accountId(), note, Timestamp.valueOf(LocalDateTime.now(clock)), id);
        notifications.toStudent(v.studentId(), "VIOLATION_RESOLVED", "Vi phạm đã được xử lý xong",
                v.violationCode() + " · " + v.ruleViolated() + (note == null ? "" : ". " + note), "violations.html?id=" + id);
        return get(id);
    }

    @Transactional
    public void delete(Long id) {
        loadPending(id);
        jdbc.update("DELETE FROM violations WHERE violation_id = ?", id);
    }

    private ViolationResponse loadPending(Long id) {
        jdbc.queryForList("SELECT violation_id FROM violations WHERE violation_id = ? FOR UPDATE", Long.class, id);
        ViolationResponse v = get(id);
        staffScope.requireStudent(v.studentId());
        if (!"PENDING".equals(v.status())) throw BusinessException.badRequest("Vi phạm đã được xử lý, không thể thay đổi");
        return v;
    }

    private void requireActiveStudent(Long studentId) {
        List<String> st = jdbc.queryForList("SELECT status FROM students WHERE student_id = ?", String.class, studentId);
        if (st.isEmpty()) throw BusinessException.notFound("Không tìm thấy sinh viên");
    }

    private String nextCode(LocalDate date) {
        String prefix = "VP" + date.format(CODE_DATE) + "-";
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM violations", Long.class);
        long seq = (count == null ? 0 : count) + 1;
        String code;
        do {
            code = prefix + String.format("%04d", seq++);
        } while (jdbc.queryForObject("SELECT COUNT(*) FROM violations WHERE violation_code = ?", Long.class, code) > 0);
        return code;
    }

    private ViolationResponse get(Long id) {
        List<ViolationResponse> rows = query(SELECT + " WHERE v.violation_id = ?", id);
        if (rows.isEmpty()) throw BusinessException.notFound("Không tìm thấy vi phạm");
        ViolationResponse v = rows.get(0);
        AccountPrincipal user = currentUser.get();
        if (user.isStudent() && !v.studentId().equals(user.studentId())) throw BusinessException.forbidden("Bạn chỉ xem được vi phạm của mình");
        return v;
    }

    private ViolationResponse byCode(String code) {
        return query(SELECT + " WHERE v.violation_code = ?", code).get(0);
    }

    private List<ViolationResponse> query(String sql, Object... args) {
        return jdbc.query(sql, (rs, i) -> new ViolationResponse(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getString(4),
                rs.getString(5), rs.getString(6), rs.getDate(7).toLocalDate(), rs.getString(8), rs.getString(9), rs.getString(10),
                rs.getString(11), rs.getString(12), rs.getString(13), rs.getString(14),
                rs.getTimestamp(15) == null ? null : rs.getTimestamp(15).toLocalDateTime(), rs.getTimestamp(16).toLocalDateTime()), args);
    }

    private static String clean(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }
}
