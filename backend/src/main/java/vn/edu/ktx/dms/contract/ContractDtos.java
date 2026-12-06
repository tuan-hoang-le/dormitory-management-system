package vn.edu.ktx.dms.contract;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.edu.ktx.dms.domain.ContractAction;
import vn.edu.ktx.dms.domain.ContractStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ContractDtos {

    private ContractDtos() {
    }

    public record CreateRequest(
            @Size(max = 30, message = "Mã hợp đồng tối đa 30 ký tự") String contractCode,
            @NotNull(message = "Vui lòng chọn sinh viên") Long studentId,
            @NotNull(message = "Vui lòng nhập ngày bắt đầu") LocalDate startDate,
            @NotNull(message = "Vui lòng nhập ngày kết thúc") LocalDate endDate,
            @NotNull(message = "Vui lòng nhập tiền phòng hằng tháng")
            @DecimalMin(value = "0", message = "Tiền phòng không được âm") BigDecimal monthlyFee) {
    }

    public record UpdateRequest(
            @Size(max = 30, message = "Mã hợp đồng tối đa 30 ký tự") String contractCode,
            LocalDate startDate,
            LocalDate endDate,
            @DecimalMin(value = "0", message = "Tiền phòng không được âm") BigDecimal monthlyFee,
            @Size(max = 500) String note) {
    }

    public record ExtendRequest(
            @NotNull(message = "Vui lòng nhập ngày kết thúc mới") LocalDate newEndDate,
            @Size(max = 500) String note) {
    }

    public record TerminateRequest(
            @NotNull(message = "Vui lòng nhập ngày kết thúc thực tế") LocalDate terminatedDate,
            @NotBlank(message = "Vui lòng nhập lý do kết thúc") @Size(max = 500) String reason) {
    }

    public record CancelRequest(@Size(max = 500) String reason) {
    }

    public record ContractResponse(
            Long id, String contractCode, Long studentId, String studentCode, String studentName, String roomCode,
            LocalDate startDate, LocalDate endDate, LocalDateTime signedAt, BigDecimal monthlyFee,
            ContractStatus status, LocalDateTime terminatedAt, String terminatedReason,
            Long daysRemaining, boolean expiringSoon, boolean needsFollowUp, LocalDateTime createdAt) {
    }

    public record HistoryResponse(Long id, ContractAction action, String oldValue, String newValue, String note,
                                  String changedBy, LocalDateTime createdAt) {
    }

    public record ContractDetail(ContractResponse contract, List<HistoryResponse> history) {
    }
}
