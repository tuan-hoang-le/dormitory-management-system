package vn.edu.ktx.dms.priority;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.ktx.dms.domain.PriorityGroup;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PriorityDiscountService {

    public record DiscountResponse(PriorityGroup priorityGroup, String label, int rank, int percent) {
    }

    public record DiscountRequest(@NotNull(message = "Vui lòng nhập mức giảm")
                                  @Min(value = 0, message = "Mức giảm từ 0 đến 100%")
                                  @Max(value = 100, message = "Mức giảm từ 0 đến 100%") Integer percent) {
    }

    private final JdbcTemplate jdbc;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Map<PriorityGroup, Integer> percents() {
        Map<PriorityGroup, Integer> result = new EnumMap<>(PriorityGroup.class);
        jdbc.query("SELECT priority_group, discount_percent FROM priority_discounts",
                rs -> {
                    result.put(PriorityGroup.valueOf(rs.getString(1)), rs.getInt(2));
                });
        return result;
    }

    @Transactional(readOnly = true)
    public Set<Long> studentsWithApprovedProof() {
        return new HashSet<>(jdbc.queryForList("""
                SELECT DISTINCT s.student_id FROM students s
                JOIN priority_requests q ON q.student_id = s.student_id AND q.priority_group = s.priority_group
                WHERE q.status = 'APPROVED'""", Long.class));
    }

    @Transactional(readOnly = true)
    public List<DiscountResponse> list() {
        Map<PriorityGroup, Integer> percents = percents();
        return Arrays.stream(PriorityGroup.values())
                .map(g -> new DiscountResponse(g, g.label(), g.rank(), percents.getOrDefault(g, 0)))
                .toList();
    }

    @Transactional
    public DiscountResponse save(PriorityGroup group, int percent) {
        Timestamp now = Timestamp.valueOf(LocalDateTime.now(clock));
        int updated = jdbc.update("UPDATE priority_discounts SET discount_percent = ?, updated_at = ? WHERE priority_group = ?",
                percent, now, group.name());
        if (updated == 0) {
            jdbc.update("INSERT INTO priority_discounts (priority_group, discount_percent, updated_at) VALUES (?, ?, ?)",
                    group.name(), percent, now);
        }
        return new DiscountResponse(group, group.label(), group.rank(), percent);
    }
}
