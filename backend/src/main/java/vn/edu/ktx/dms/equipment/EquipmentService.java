package vn.edu.ktx.dms.equipment;

import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.domain.AssignmentStatus;
import vn.edu.ktx.dms.repository.RoomAssignmentRepository;
import vn.edu.ktx.dms.repository.RoomRepository;
import vn.edu.ktx.dms.security.AccountPrincipal;
import vn.edu.ktx.dms.security.CurrentUser;
import vn.edu.ktx.dms.security.StaffScope;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Quản lý thiết bị, vật tư theo phòng (room_id NULL = trong kho).
 * Nhân viên thêm, sửa, phân bổ, đổi trạng thái trong tòa mình phụ trách; sinh viên xem thiết bị phòng mình đang ở
 * (báo hỏng qua chức năng Báo sự cố); quản trị viên theo dõi toàn bộ.
 */
@Service
@RequiredArgsConstructor
public class EquipmentService {

    public enum Status { GOOD, BROKEN, REPAIRING, LIQUIDATED }

    public record EquipmentRequest(@Size(max = 30) String equipmentCode,
                                   @NotBlank(message = "Vui lòng nhập tên thiết bị") @Size(max = 100) String name,
                                   Long roomId,
                                   @NotNull(message = "Vui lòng nhập số lượng") @Min(value = 0, message = "Số lượng không được âm") Integer quantity,
                                   @DecimalMin(value = "0", message = "Giá trị không được âm") BigDecimal unitValue,
                                   Status status,
                                   @Size(max = 500) String note) {
    }

    public record StatusRequest(@NotNull(message = "Vui lòng chọn trạng thái") Status status, @Size(max = 500) String note) {
    }

    public record EquipmentResponse(Long id, String equipmentCode, String name, Long roomId, String roomCode, String building,
                                    int quantity, BigDecimal unitValue, BigDecimal totalValue, String status, String note,
                                    LocalDateTime updatedAt) {
    }

    private static final String SELECT = """
            SELECT e.equipment_id, e.equipment_code, e.name, e.room_id, r.room_code, r.building, e.quantity, e.unit_value,
                   e.status, e.note, e.updated_at
            FROM equipment e LEFT JOIN rooms r ON r.room_id = e.room_id
            """;

    private final JdbcTemplate jdbc;
    private final CurrentUser currentUser;
    private final StaffScope staffScope;
    private final RoomRepository roomRepository;
    private final RoomAssignmentRepository assignmentRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<EquipmentResponse> list(Long roomId, String status, String keyword) {
        AccountPrincipal user = currentUser.get();
        if (user.isStudent()) {
            Long own = assignmentRepository.findByStudentIdAndStatus(currentUser.requireStudentId(), AssignmentStatus.ACTIVE)
                    .map(a -> a.getRoom().getId()).orElse(null);
            if (own == null) return List.of();
            return query(SELECT + " WHERE e.room_id = ? AND e.status <> 'LIQUIDATED' ORDER BY e.name", own);
        }
        Set<String> scope = staffScope.buildings();
        String q = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        return query(SELECT + " ORDER BY CASE WHEN r.room_code IS NULL THEN 1 ELSE 0 END, r.room_code, e.equipment_code").stream()
                .filter(e -> e.roomId() == null || StaffScope.allowsBuilding(scope, e.building()))
                .filter(e -> roomId == null || (roomId == 0 ? e.roomId() == null : roomId.equals(e.roomId())))
                .filter(e -> !StringUtils.hasText(status) || e.status().equals(status))
                .filter(e -> q.isEmpty() || e.equipmentCode().toLowerCase(Locale.ROOT).contains(q)
                        || e.name().toLowerCase(Locale.ROOT).contains(q)
                        || (e.roomCode() != null && e.roomCode().toLowerCase(Locale.ROOT).contains(q)))
                .toList();
    }

    @Transactional
    public EquipmentResponse create(EquipmentRequest req) {
        requireRoom(req.roomId());
        String code = StringUtils.hasText(req.equipmentCode()) ? req.equipmentCode().trim().toUpperCase(Locale.ROOT) : nextCode();
        if (count("SELECT COUNT(*) FROM equipment WHERE equipment_code = ?", code) > 0) {
            throw BusinessException.conflict("Mã thiết bị " + code + " đã tồn tại");
        }
        Timestamp now = Timestamp.valueOf(LocalDateTime.now(clock));
        jdbc.update("""
                INSERT INTO equipment (equipment_code, name, room_id, quantity, unit_value, status, note, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                code, req.name().trim(), req.roomId(), req.quantity(), req.unitValue() == null ? BigDecimal.ZERO : req.unitValue(),
                (req.status() == null ? Status.GOOD : req.status()).name(), clean(req.note()), now, now);
        return query(SELECT + " WHERE e.equipment_code = ?", code).get(0);
    }

    @Transactional
    public EquipmentResponse update(Long id, EquipmentRequest req) {
        EquipmentResponse old = load(id);
        requireRoom(req.roomId());
        String code = StringUtils.hasText(req.equipmentCode()) ? req.equipmentCode().trim().toUpperCase(Locale.ROOT) : old.equipmentCode();
        if (!code.equals(old.equipmentCode()) && count("SELECT COUNT(*) FROM equipment WHERE equipment_code = ?", code) > 0) {
            throw BusinessException.conflict("Mã thiết bị " + code + " đã tồn tại");
        }
        jdbc.update("""
                UPDATE equipment SET equipment_code = ?, name = ?, room_id = ?, quantity = ?, unit_value = ?, status = ?, note = ?, updated_at = ?
                WHERE equipment_id = ?""",
                code, req.name().trim(), req.roomId(), req.quantity(), req.unitValue() == null ? old.unitValue() : req.unitValue(),
                (req.status() == null ? Status.valueOf(old.status()) : req.status()).name(), clean(req.note()),
                Timestamp.valueOf(LocalDateTime.now(clock)), id);
        return load(id);
    }

    @Transactional
    public EquipmentResponse changeStatus(Long id, StatusRequest req) {
        EquipmentResponse old = load(id);
        jdbc.update("UPDATE equipment SET status = ?, note = COALESCE(?, note), updated_at = ? WHERE equipment_id = ?",
                req.status().name(), clean(req.note()), Timestamp.valueOf(LocalDateTime.now(clock)), old.id());
        return load(id);
    }

    @Transactional
    public void delete(Long id) {
        load(id);
        jdbc.update("DELETE FROM equipment WHERE equipment_id = ?", id);
    }

    private EquipmentResponse load(Long id) {
        List<EquipmentResponse> rows = query(SELECT + " WHERE e.equipment_id = ?", id);
        if (rows.isEmpty()) throw BusinessException.notFound("Không tìm thấy thiết bị");
        EquipmentResponse e = rows.get(0);
        if (e.roomId() != null) staffScope.requireBuilding(e.building());
        return e;
    }

    private void requireRoom(Long roomId) {
        if (roomId == null) return;
        staffScope.require(roomRepository.findById(roomId).orElseThrow(() -> BusinessException.notFound("Không tìm thấy phòng")));
    }

    private String nextCode() {
        long seq = count("SELECT COUNT(*) FROM equipment") + 1;
        String code;
        do {
            code = String.format("TB-%04d", seq++);
        } while (count("SELECT COUNT(*) FROM equipment WHERE equipment_code = ?", code) > 0);
        return code;
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private List<EquipmentResponse> query(String sql, Object... args) {
        return jdbc.query(sql, (rs, i) -> {
            BigDecimal unit = rs.getBigDecimal(8);
            int qty = rs.getInt(7);
            return new EquipmentResponse(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getObject(4) == null ? null : rs.getLong(4),
                    rs.getString(5), rs.getString(6), qty, unit, unit.multiply(BigDecimal.valueOf(qty)), rs.getString(9), rs.getString(10),
                    rs.getTimestamp(11).toLocalDateTime());
        }, args);
    }

    private static String clean(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }
}
