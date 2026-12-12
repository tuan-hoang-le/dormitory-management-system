package vn.edu.ktx.dms.security;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.domain.AccountRole;
import vn.edu.ktx.dms.domain.Room;

import java.util.*;

/**
 * Phân khu cho nhân viên: mỗi nhân viên chỉ thao tác trên các tòa được giao (bảng staff_buildings).
 * <ul>
 *     <li>Quản trị viên, sinh viên và nhân viên chưa được giao tòa nào: không giới hạn theo tòa
 *     (sinh viên vẫn bị giới hạn theo dữ liệu của chính mình ở từng service).</li>
 *     <li>Dữ liệu gắn với sinh viên (hợp đồng, hóa đơn) thuộc tòa của phòng gần nhất sinh viên đã/đang ở.
 *     Sinh viên chưa từng được phân phòng thì mọi nhân viên đều thấy, để có thể xếp phòng.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class StaffScope {

    private final CurrentUser currentUser;
    private final JdbcTemplate jdbc;

    private static final String NO_LIMIT = "__ALL__";

    /** Tập tòa được phép, hoặc {@code null} nếu không giới hạn. Lưu tạm trong request để không truy vấn lặp lại. */
    @SuppressWarnings("unchecked")
    public Set<String> buildings() {
        AccountPrincipal user = currentUser.get();
        if (user.role() != AccountRole.STAFF) return null;
        Object cached = requestCache("ktx.scope.buildings");
        if (cached != null) return NO_LIMIT.equals(cached) ? null : (Set<String>) cached;
        Set<String> result = buildingsOf(user.accountId());
        putRequestCache("ktx.scope.buildings", result == null ? NO_LIMIT : result);
        return result;
    }

    private static Object requestCache(String key) {
        var attrs = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        return attrs == null ? null : attrs.getAttribute(key, org.springframework.web.context.request.RequestAttributes.SCOPE_REQUEST);
    }

    private static void putRequestCache(String key, Object value) {
        var attrs = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if (attrs != null) attrs.setAttribute(key, value, org.springframework.web.context.request.RequestAttributes.SCOPE_REQUEST);
    }

    public Set<String> buildingsOf(Long accountId) {
        List<String> rows = jdbc.queryForList(
                "SELECT building FROM staff_buildings WHERE account_id = ? ORDER BY building", String.class, accountId);
        return rows.isEmpty() ? null : new TreeSet<>(rows);
    }

    public void assign(Long accountId, Collection<String> buildings) {
        jdbc.update("DELETE FROM staff_buildings WHERE account_id = ?", accountId);
        if (buildings == null) return;
        new TreeSet<>(buildings.stream().filter(Objects::nonNull).map(b -> b.trim().toUpperCase(Locale.ROOT))
                .filter(b -> !b.isEmpty()).toList())
                .forEach(b -> jdbc.update("INSERT INTO staff_buildings (account_id, building) VALUES (?, ?)", accountId, b));
    }

    public static boolean allows(Set<String> scope, Room room) {
        return scope == null || room == null || scope.contains(room.getBuilding());
    }

    public static boolean allowsBuilding(Set<String> scope, String building) {
        return scope == null || building == null || scope.contains(building);
    }

    public boolean allows(Room room) {
        return allows(buildings(), room);
    }

    public void require(Room room) {
        Set<String> scope = buildings();
        if (!allows(scope, room)) {
            throw BusinessException.forbidden("Phòng " + room.getRoomCode() + " thuộc tòa " + room.getBuilding()
                    + ", ngoài khu bạn phụ trách (tòa " + String.join(", ", scope) + ")");
        }
    }

    public void requireBuilding(String building) {
        Set<String> scope = buildings();
        if (!allowsBuilding(scope, building)) {
            throw BusinessException.forbidden("Tòa " + building + " ngoài khu bạn phụ trách (tòa " + String.join(", ", scope) + ")");
        }
    }

    /** Tòa của phòng gần nhất (theo ngày bắt đầu) mà mỗi sinh viên đã hoặc đang ở. */
    @SuppressWarnings("unchecked")
    public Map<Long, String> buildingByStudent() {
        Object cached = requestCache("ktx.scope.byStudent");
        if (cached != null) return (Map<Long, String>) cached;
        Map<Long, String> result = new HashMap<>();
        jdbc.query("""
                SELECT a.student_id, r.building FROM room_assignments a
                JOIN rooms r ON r.room_id = a.room_id
                ORDER BY a.student_id, a.start_date, a.assignment_id""",
                rs -> { result.put(rs.getLong(1), rs.getString(2)); });
        putRequestCache("ktx.scope.byStudent", result);
        return result;
    }

    public static boolean allowsStudent(Set<String> scope, Map<Long, String> buildingByStudent, Long studentId) {
        return scope == null || !buildingByStudent.containsKey(studentId) || scope.contains(buildingByStudent.get(studentId));
    }

    public void requireStudent(Long studentId) {
        Set<String> scope = buildings();
        if (scope == null) return;
        Map<Long, String> map = buildingByStudent();
        if (!allowsStudent(scope, map, studentId)) {
            throw BusinessException.forbidden("Sinh viên này ở tòa " + map.get(studentId)
                    + ", ngoài khu bạn phụ trách (tòa " + String.join(", ", scope) + ")");
        }
    }
}
