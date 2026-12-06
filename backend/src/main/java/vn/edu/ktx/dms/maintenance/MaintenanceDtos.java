package vn.edu.ktx.dms.maintenance;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import vn.edu.ktx.dms.domain.RequestCategory;
import vn.edu.ktx.dms.domain.RequestPriority;
import vn.edu.ktx.dms.domain.RequestStatus;

import java.time.LocalDateTime;
import java.util.List;

public final class MaintenanceDtos {

    private MaintenanceDtos() {
    }

    public record CreateRequest(
            @NotBlank(message = "Vui lòng nhập tiêu đề") @Size(max = 200, message = "Tiêu đề tối đa 200 ký tự") String title,
            @NotNull(message = "Vui lòng chọn loại sự cố") RequestCategory category,
            @NotBlank(message = "Vui lòng mô tả sự cố") @Size(max = 2000, message = "Mô tả tối đa 2000 ký tự") String description,
            @Size(max = 500, message = "Đường dẫn ảnh tối đa 500 ký tự")
            @Pattern(regexp = "^\\s*(https?://\\S+)?\\s*$", flags = Pattern.Flag.CASE_INSENSITIVE,
                    message = "Link ảnh phải bắt đầu bằng http:// hoặc https://") String imageUrl) {
    }

    public record AcceptRequest(
            @NotNull(message = "Vui lòng chọn mức độ ưu tiên") RequestPriority priority,
            Long assignedTo,
            @Size(max = 2000) String note) {
    }

    public record RejectRequest(
            @NotBlank(message = "Vui lòng nhập lý do từ chối") @Size(max = 500) String reason) {
    }

    public record ProgressRequest(
            @NotBlank(message = "Vui lòng nhập nội dung cập nhật") @Size(max = 2000) String note) {
    }

    public record ResolveRequest(
            @NotBlank(message = "Vui lòng nhập kết quả xử lý") @Size(max = 2000) String resolutionNote) {
    }

    public record ReassignRequest(
            @NotNull(message = "Vui lòng chọn nhân viên phụ trách") Long assignedTo,
            @Size(max = 2000) String note) {
    }

    public record RequestResponse(
            Long id, String requestCode, Long studentId, String studentCode, String studentName,
            Long roomId, String roomCode, String title, RequestCategory category, String description, String imageUrl,
            RequestPriority priority, RequestStatus status, Long assignedToId, String assignedToName,
            String resolutionNote, String rejectionReason, LocalDateTime resolvedAt,
            LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public record HistoryResponse(Long id, String updatedBy, RequestStatus oldStatus, RequestStatus newStatus,
                                  String note, LocalDateTime createdAt) {
    }

    public record RequestDetail(RequestResponse request, List<HistoryResponse> history) {
    }
}
