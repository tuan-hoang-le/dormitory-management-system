package vn.edu.ktx.dms.registration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.edu.ktx.dms.domain.AssignmentStatus;
import vn.edu.ktx.dms.domain.ContractStatus;
import vn.edu.ktx.dms.domain.RegistrationStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class RegistrationDtos {

    private RegistrationDtos() {
    }

    public record CreateRegistrationRequest(Long preferredRoomId) {
    }

    public record ApproveRequest(
            Long roomId,
            LocalDate startDate,
            @Size(max = 500, message = "Lý do tối đa 500 ký tự") String reason
    ) {
    }

    public record RejectRequest(
            @NotBlank(message = "Vui lòng nhập lý do từ chối")
            @Size(max = 500, message = "Lý do tối đa 500 ký tự") String reason
    ) {
    }

    public record AssignRequest(
            @NotNull(message = "Vui lòng chọn sinh viên") Long studentId,
            @NotNull(message = "Vui lòng chọn phòng") Long roomId,
            LocalDate startDate,
            @Size(max = 500, message = "Lý do tối đa 500 ký tự") String reason
    ) {
    }

    public record TransferRequest(
            @NotNull(message = "Vui lòng chọn sinh viên") Long studentId,
            @NotNull(message = "Vui lòng chọn phòng mới") Long newRoomId,
            LocalDate transferDate,
            @NotBlank(message = "Vui lòng nhập lý do chuyển phòng")
            @Size(max = 500, message = "Lý do tối đa 500 ký tự") String reason
    ) {
    }

    public record CheckoutRequest(
            @NotNull(message = "Vui lòng chọn sinh viên") Long studentId,
            LocalDate endDate,
            @Size(max = 500, message = "Lý do tối đa 500 ký tự") String reason
    ) {
    }

    public record RegistrationResponse(
            Long id,
            Long studentId,
            String studentCode,
            String studentName,
            String className,
            Long preferredRoomId,
            String preferredRoomCode,
            String preferredRoomName,
            RegistrationStatus status,
            LocalDateTime registeredAt,
            String reviewedByName,
            LocalDateTime reviewedAt,
            String rejectionReason,
            Long assignedRoomId,
            String assignedRoomCode
    ) {
    }

    public record AssignmentResponse(
            Long id,
            Long contractId,
            String contractCode,
            ContractStatus contractStatus,
            boolean hasActiveContract,
            Long studentId,
            String studentCode,
            String studentName,
            Long roomId,
            String roomCode,
            String roomName,
            Long registrationId,
            String assignedByName,
            LocalDate startDate,
            LocalDate endDate,
            AssignmentStatus status,
            String reason,
            LocalDateTime createdAt
    ) {
    }
}
