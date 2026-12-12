package vn.edu.ktx.dms.approval;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.edu.ktx.dms.domain.ApprovalAction;
import vn.edu.ktx.dms.domain.ApprovalStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class ApprovalDtos {

    private ApprovalDtos() {
    }

    public record CreateRequest(
            @NotNull(message = "Vui lòng chọn loại đề xuất") ApprovalAction actionType,
            @NotNull(message = "Thiếu đối tượng cần đề xuất") Long targetId,
            @NotBlank(message = "Vui lòng nhập lý do") @Size(max = 1000) String reason,
            LocalDate terminatedDate) {
    }

    public record ReviewRequest(@Size(max = 1000) String note) {
    }

    public record ApprovalResponse(Long id, ApprovalAction actionType, Long targetId, String targetLabel,
                                   LocalDate terminatedDate, String reason, ApprovalStatus status,
                                   Long requestedById, String requestedByName, String reviewedByName,
                                   String reviewNote, LocalDateTime createdAt, LocalDateTime reviewedAt) {
    }
}
