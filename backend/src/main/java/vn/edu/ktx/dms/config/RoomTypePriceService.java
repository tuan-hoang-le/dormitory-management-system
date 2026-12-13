package vn.edu.ktx.dms.config;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.ktx.dms.common.BusinessException;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Bảng giá thuê theo loại phòng do quản trị viên cấu hình. */
@Service
@RequiredArgsConstructor
public class RoomTypePriceService {

    public record RoomTypePrice(String roomType, BigDecimal monthlyPrice, String description, long rooms, LocalDateTime updatedAt) {
    }

    public record PriceRequest(@NotBlank(message = "Vui lòng nhập loại phòng") @Size(max = 50) String roomType,
                               @NotNull(message = "Vui lòng nhập giá thuê")
                               @DecimalMin(value = "0", message = "Giá thuê không được âm") BigDecimal monthlyPrice,
                               @Size(max = 255) String description) {
    }

    private final JdbcTemplate jdbc;
    private final Clock clock;

    /** Mọi loại phòng đang có (từ bảng giá và từ danh sách phòng), kèm giá nếu đã cấu hình. */
    @Transactional(readOnly = true)
    public List<RoomTypePrice> list() {
        return jdbc.query("""
                SELECT t.room_type, p.monthly_price, p.description,
                       (SELECT COUNT(*) FROM rooms r WHERE r.room_type = t.room_type), p.updated_at
                FROM (SELECT room_type FROM room_type_prices
                      UNION SELECT DISTINCT room_type FROM rooms WHERE room_type IS NOT NULL) t
                LEFT JOIN room_type_prices p ON p.room_type = t.room_type
                ORDER BY t.room_type""", (rs, i) -> new RoomTypePrice(rs.getString(1), rs.getBigDecimal(2), rs.getString(3),
                rs.getLong(4), rs.getTimestamp(5) == null ? null : rs.getTimestamp(5).toLocalDateTime()));
    }

    @Transactional(readOnly = true)
    public Map<String, BigDecimal> priceMap() {
        Map<String, BigDecimal> m = new HashMap<>();
        jdbc.query("SELECT room_type, monthly_price FROM room_type_prices", rs -> { m.put(rs.getString(1), rs.getBigDecimal(2)); });
        return m;
    }

    /** Bảng giá ít thay đổi nên giữ trong bộ nhớ, xóa khi quản trị viên sửa giá (tránh truy vấn lặp khi liệt kê phòng). */
    private volatile Map<String, BigDecimal> cache;

    public BigDecimal priceOf(String roomType) {
        if (roomType == null) return null;
        Map<String, BigDecimal> m = cache;
        if (m == null) cache = m = Map.copyOf(priceMap());
        return m.get(roomType.trim());
    }

    @Transactional
    public RoomTypePrice save(PriceRequest req) {
        String type = req.roomType().trim();
        Timestamp now = Timestamp.valueOf(LocalDateTime.now(clock));
        String desc = req.description() == null || req.description().isBlank() ? null : req.description().trim();
        int n = jdbc.update("UPDATE room_type_prices SET monthly_price = ?, description = ?, updated_at = ? WHERE room_type = ?",
                req.monthlyPrice(), desc, now, type);
        if (n == 0) {
            jdbc.update("INSERT INTO room_type_prices (room_type, monthly_price, description, updated_at) VALUES (?, ?, ?, ?)",
                    type, req.monthlyPrice(), desc, now);
        }
        cache = null;
        return list().stream().filter(p -> p.roomType().equals(type)).findFirst().orElseThrow();
    }

    @Transactional
    public void delete(String roomType) {
        if (jdbc.update("DELETE FROM room_type_prices WHERE room_type = ?", roomType) == 0) {
            throw BusinessException.notFound("Loại phòng chưa có giá");
        }
        cache = null;
    }
}
