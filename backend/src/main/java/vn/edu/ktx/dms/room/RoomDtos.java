package vn.edu.ktx.dms.room;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.edu.ktx.dms.domain.RoomStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class RoomDtos {

    private RoomDtos() {
    }

    public record RoomRequest(
            @NotBlank(message = "Vui lòng nhập mã phòng")
            @Size(max = 20, message = "Mã phòng tối đa 20 ký tự") String roomCode,
            @Size(max = 100, message = "Tên phòng tối đa 100 ký tự") String roomName,
            @Size(max = 20, message = "Tên tòa tối đa 20 ký tự") String building,
            @Size(max = 50, message = "Loại phòng tối đa 50 ký tự") String roomType,
            @Min(value = 0, message = "Số tầng không hợp lệ") Integer floorNumber,
            @NotNull(message = "Vui lòng nhập sức chứa")
            @Min(value = 1, message = "Sức chứa phải là số nguyên dương (>= 1)")
            @Max(value = 50, message = "Sức chứa tối đa 50") Integer capacity,
            @Size(max = 1000, message = "Mô tả tối đa 1000 ký tự") String description
    ) {
    }

    public record StatusRequest(
            @NotNull(message = "Vui lòng chọn trạng thái phòng") RoomStatus status
    ) {
    }

    public record RoomResponse(
            Long id,
            String roomCode,
            String roomName,
            String building,
            String roomType,
            Integer floorNumber,
            int capacity,
            long occupied,
            long freeSlots,
            RoomStatus status,
            String description,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            java.math.BigDecimal monthlyPrice
    ) {
    }

    public record ResidentSummary(
            Long assignmentId,
            Long studentId,
            String studentCode,
            String fullName,
            String className,
            String phoneNumber,
            LocalDate startDate
    ) {
    }

    public record RoomDetail(
            RoomResponse room,
            List<ResidentSummary> residents
    ) {
    }

    public record AvailabilityResponse(
            Long roomId,
            String roomCode,
            String roomName,
            RoomStatus status,
            int capacity,
            long occupied,
            long freeSlots,
            boolean available,
            String message
    ) {
    }

    public record DeleteResult(
            Long id,
            String roomCode,
            boolean deleted,
            RoomStatus status,
            String message
    ) {
    }
}
