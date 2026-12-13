package vn.edu.ktx.dms.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Quản lý nhân viên (quản trị viên): danh sách nhân viên kèm khu phụ trách, khối lượng việc,
 * độ phủ của từng tòa và các sự cố đang chờ giao việc. Các thao tác (tạo, khóa, giao tòa, giao việc)
 * dùng lại API tài khoản và sự cố để quy tắc nghiệp vụ chỉ nằm ở một chỗ.
 */
@RestController
@RequestMapping("/api/staff-members")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class StaffController {

    private final JdbcTemplate jdbc;
    private final java.time.Clock clock;

    public record StaffMember(Long id, String username, String fullName, String phoneNumber, String position,
                              String status, LocalDateTime lastLoginAt,
                              List<String> buildings, long inProgressRequests, long resolvedThisMonth,
                              long pendingApprovals) {
    }

    public record BuildingCoverage(String building, long rooms, List<String> dedicatedStaff, long pendingRequests) {
    }

    public record PendingRequest(Long id, String requestCode, String title, String roomCode, String building,
                                 String priority, LocalDateTime createdAt) {
    }

    public record Overview(List<StaffMember> staff, List<BuildingCoverage> buildings, List<PendingRequest> pendingRequests) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Overview overview() {
        Map<Long, List<String>> buildingsByStaff = new HashMap<>();
        jdbc.query("SELECT account_id, building FROM staff_buildings ORDER BY building",
                rs -> { buildingsByStaff.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(rs.getString(2)); });
        Map<Long, Long> inProgress = counts("SELECT assigned_to, COUNT(*) FROM maintenance_requests WHERE status = 'IN_PROGRESS' AND assigned_to IS NOT NULL GROUP BY assigned_to");
        LocalDateTime monthStart = LocalDateTime.now(clock).withDayOfMonth(1).toLocalDate().atStartOfDay();
        Map<Long, Long> resolved = counts("SELECT assigned_to, COUNT(*) FROM maintenance_requests WHERE status = 'RESOLVED' AND assigned_to IS NOT NULL AND resolved_at >= ? GROUP BY assigned_to", monthStart);
        Map<Long, Long> approvals = counts("SELECT requested_by, COUNT(*) FROM approval_requests WHERE status = 'PENDING' GROUP BY requested_by");

        List<StaffMember> staff = jdbc.query("""
                SELECT account_id, username, full_name, status, last_login_at, phone_number, position FROM accounts
                WHERE role = 'STAFF' ORDER BY status, full_name""", (rs, i) -> {
            long id = rs.getLong(1);
            var last = rs.getTimestamp(5);
            return new StaffMember(id, rs.getString(2), rs.getString(3), rs.getString(6), rs.getString(7), rs.getString(4),
                    last == null ? null : last.toLocalDateTime(),
                    buildingsByStaff.getOrDefault(id, List.of()),
                    inProgress.getOrDefault(id, 0L), resolved.getOrDefault(id, 0L), approvals.getOrDefault(id, 0L));
        });

        Map<String, Long> pendingByBuilding = new HashMap<>();
        List<PendingRequest> pending = jdbc.query("""
                SELECT m.request_id, m.request_code, m.title, r.room_code, r.building, m.priority, m.created_at
                FROM maintenance_requests m JOIN rooms r ON r.room_id = m.room_id
                WHERE m.status = 'PENDING' ORDER BY m.created_at""", (rs, i) -> new PendingRequest(rs.getLong(1),
                rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6),
                rs.getTimestamp(7).toLocalDateTime()));
        pending.forEach(p -> pendingByBuilding.merge(p.building(), 1L, Long::sum));

        List<BuildingCoverage> coverage = jdbc.query("SELECT building, COUNT(*) FROM rooms GROUP BY building ORDER BY building",
                (rs, i) -> {
                    String b = rs.getString(1);
                    List<String> names = staff.stream()
                            .filter(s -> "ACTIVE".equals(s.status()) && s.buildings().contains(b))
                            .map(StaffMember::fullName).toList();
                    return new BuildingCoverage(b, rs.getLong(2), names, pendingByBuilding.getOrDefault(b, 0L));
                });
        return new Overview(staff, coverage, pending);
    }

    private Map<Long, Long> counts(String sql, Object... args) {
        Map<Long, Long> m = new HashMap<>();
        jdbc.query(sql, rs -> { m.put(rs.getLong(1), rs.getLong(2)); }, args);
        return m;
    }
}
