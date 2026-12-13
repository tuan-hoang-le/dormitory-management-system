package vn.edu.ktx.dms.common;

import java.util.List;
import java.util.Map;

/**
 * Một đoạn danh sách cho bảng tải dần (offset + limit) kèm tổng số và số liệu tóm tắt cho bộ lọc.
 */
public record PageResult<T>(List<T> items, long total, int offset, int limit, Map<String, Object> summary) {

    public static final int MAX_LIMIT = 200;

    /**
     * Đếm theo trạng thái trên danh sách chưa lọc trạng thái (để hiện số trên các nút lọc), rồi lọc trạng thái và cắt đoạn.
     */
    public static <T> PageResult<T> byStatus(List<T> all, java.util.function.Function<T, String> statusOf, String status,
                                             int offset, int limit, Map<String, Object> extra) {
        Map<String, Long> counts = new java.util.TreeMap<>();
        for (T t : all) counts.merge(String.valueOf(statusOf.apply(t)), 1L, Long::sum);
        List<T> rows = status == null || status.isBlank() ? all
                : all.stream().filter(t -> status.equalsIgnoreCase(String.valueOf(statusOf.apply(t)))).toList();
        Map<String, Object> summary = new java.util.LinkedHashMap<>();
        summary.put("byStatus", counts);
        summary.put("all", (long) all.size());
        if (extra != null) summary.putAll(extra);
        return slice(rows, offset, limit, summary);
    }

    /** Cắt một đoạn từ danh sách đã lọc sẵn (dùng cho danh sách vài nghìn dòng đã có logic lọc trong service). */
    public static <T> PageResult<T> slice(List<T> all, int offset, int limit, Map<String, Object> summary) {
        int lim = Math.max(1, Math.min(limit, MAX_LIMIT));
        int from = Math.min(Math.max(0, offset), all.size());
        int to = Math.min(all.size(), from + lim);
        return new PageResult<>(List.copyOf(all.subList(from, to)), all.size(), from, lim, summary);
    }
}
