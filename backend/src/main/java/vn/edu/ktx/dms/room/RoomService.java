package vn.edu.ktx.dms.room;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.domain.*;
import vn.edu.ktx.dms.repository.*;
import vn.edu.ktx.dms.room.RoomDtos.*;
import vn.edu.ktx.dms.security.CurrentUser;
import vn.edu.ktx.dms.security.StaffScope;

import java.util.Set;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RoomService {

    private final RoomRepository roomRepository;
    private final RoomAssignmentRepository assignmentRepository;
    private final RoomRegistrationRepository registrationRepository;
    private final UtilityReadingRepository utilityReadingRepository;
    private final MaintenanceRequestRepository maintenanceRepository;
    private final RoomOccupancyService occupancyService;
    private final CurrentUser currentUser;
    private final StaffScope staffScope;
    private final vn.edu.ktx.dms.config.RoomTypePriceService priceService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<RoomResponse> list(String keyword, String roomType, Integer floor, RoomStatus status, Integer minFree) {
        Map<Long, Long> occupancy = occupancyService.activeCountByRoom();
        String q = normalizeLower(keyword);
        String type = normalizeLower(roomType);
        Set<String> scope = staffScope.buildings();
        Long ownRoomId = studentRoomId();
        boolean student = currentUser.get().isStudent();

        return roomRepository.findAll().stream()
                .filter(r -> StaffScope.allows(scope, r))
                .filter(r -> !student || (ownRoomId != null ? r.getId().equals(ownRoomId) : r.acceptsResidents()))
                .sorted(Comparator.comparing(Room::getRoomCode))
                .filter(r -> status == null || r.getStatus() == status)
                .filter(r -> floor == null || floor.equals(r.getFloorNumber()))
                .filter(r -> type.isEmpty() || (r.getRoomType() != null && r.getRoomType().trim().toLowerCase(Locale.ROOT).equals(type)))
                .filter(r -> q.isEmpty() || contains(r.getRoomCode(), q) || contains(r.getRoomName(), q))
                .map(r -> toResponse(r, occupancy.getOrDefault(r.getId(), 0L)))
                .filter(res -> minFree == null || minFree <= 0 || res.freeSlots() >= minFree)
                .toList();
    }

    /**
     * Một đoạn danh sách phòng cho bảng tải dần, kèm tóm tắt sức chứa theo tòa (trong phạm vi được xem).
     * Vài trăm phòng: lọc trong bộ nhớ như list() để giữ nguyên quy tắc phạm vi tòa / sinh viên.
     */
    @Transactional(readOnly = true)
    public vn.edu.ktx.dms.common.PageResult<RoomResponse> page(String keyword, String building, String roomType, Integer floor,
                                                              RoomStatus status, boolean availableOnly, int offset, int limit) {
        List<RoomResponse> visible = list(null, null, null, null, null);
        String b = building == null ? "" : building.trim().toUpperCase(Locale.ROOT);
        List<RoomResponse> rows = (availableOnly ? listAvailable(keyword, roomType, floor, null) : list(keyword, roomType, floor, status, null))
                .stream().filter(r -> b.isEmpty() || b.equalsIgnoreCase(r.building())).toList();
        Map<String, Map<String, Long>> byBuilding = new java.util.TreeMap<>();
        for (RoomResponse r : visible) {
            Map<String, Long> m = byBuilding.computeIfAbsent(r.building() == null ? "?" : r.building(), k -> new java.util.LinkedHashMap<>());
            m.merge("rooms", 1L, Long::sum);
            m.merge("capacity", (long) r.capacity(), Long::sum);
            m.merge("occupied", r.occupied(), Long::sum);
            m.merge("free", r.freeSlots(), Long::sum);
        }
        return vn.edu.ktx.dms.common.PageResult.slice(rows, offset, limit, Map.of("byBuilding", byBuilding));
    }

    @Transactional(readOnly = true)
    public List<RoomResponse> listAvailable(String keyword, String roomType, Integer floor, Integer minFree) {
        int required = (minFree == null || minFree < 1) ? 1 : minFree;
        return list(keyword, roomType, floor, null, required).stream()
                .filter(r -> r.status() != RoomStatus.MAINTENANCE && r.status() != RoomStatus.INACTIVE)
                .toList();
    }

    @Transactional(readOnly = true)
    public RoomDetail detail(Long id) {
        Room room = load(id);
        staffScope.require(room);
        Long ownRoomId = studentRoomId();
        if (ownRoomId != null && !ownRoomId.equals(id)) {
            throw BusinessException.forbidden("Bạn chỉ xem được thông tin phòng mình đang ở");
        }
        long occupied = assignmentRepository.countByRoomIdAndStatus(id, AssignmentStatus.ACTIVE);
        List<ResidentSummary> residents = currentUser.get().isStudent()
                ? List.of()
                : assignmentRepository.findByRoomIdAndStatusWithStudent(id, AssignmentStatus.ACTIVE).stream()
                .map(a -> new ResidentSummary(a.getId(), a.getStudent().getId(), a.getStudent().getStudentCode(),
                        a.getStudent().getFullName(), a.getStudent().getClassName(), a.getStudent().getPhoneNumber(),
                        a.getStartDate()))
                .toList();
        return new RoomDetail(toResponse(room, occupied), residents);
    }

    /** Phòng sinh viên đang ở (null nếu không phải sinh viên hoặc chưa có phòng). */
    private Long studentRoomId() {
        var user = currentUser.get();
        if (!user.isStudent() || user.studentId() == null) return null;
        return assignmentRepository.findByStudentIdAndStatus(user.studentId(), AssignmentStatus.ACTIVE)
                .map(a -> a.getRoom().getId()).orElse(null);
    }

    @Transactional(readOnly = true)
    public AvailabilityResponse checkAvailability(Long id) {
        Room room = load(id);
        long occupied = assignmentRepository.countByRoomIdAndStatus(id, AssignmentStatus.ACTIVE);
        long free = room.acceptsResidents() ? Math.max(0, room.getCapacity() - occupied) : 0;
        boolean available = room.acceptsResidents() && free > 0;
        String message;
        if (room.getStatus() == RoomStatus.MAINTENANCE) {
            message = "Phòng đang bảo trì, tạm thời không tiếp nhận sinh viên";
        } else if (room.getStatus() == RoomStatus.INACTIVE) {
            message = "Phòng đã ngừng sử dụng";
        } else if (free <= 0) {
            message = "Phòng đã đủ sức chứa (" + occupied + "/" + room.getCapacity() + ")";
        } else {
            message = "Phòng còn " + free + " chỗ trống (" + occupied + "/" + room.getCapacity() + ")";
        }
        return new AvailabilityResponse(room.getId(), room.getRoomCode(), room.getRoomName(), room.getStatus(),
                room.getCapacity(), occupied, free, available, message);
    }

    @Transactional
    public RoomResponse create(RoomRequest req) {
        String code = req.roomCode().trim();
        if (roomRepository.existsByRoomCodeIgnoreCase(code)) {
            throw BusinessException.conflict("Mã phòng " + code + " đã tồn tại");
        }
        String building = buildingOf(req.building(), code);
        staffScope.requireBuilding(building);
        LocalDateTime now = LocalDateTime.now(clock);
        Room room = new Room();
        room.setRoomCode(code);
        room.setBuilding(building);
        room.setRoomName(StringUtils.hasText(req.roomName()) ? req.roomName().trim() : "Phòng " + code);
        room.setRoomType(clean(req.roomType()));
        room.setFloorNumber(req.floorNumber());
        room.setCapacity(req.capacity());
        room.setStatus(RoomStatus.EMPTY);
        room.setDescription(clean(req.description()));
        room.setCreatedAt(now);
        room.setUpdatedAt(now);
        roomRepository.save(room);
        return toResponse(room, 0);
    }

    @Transactional
    public RoomResponse update(Long id, RoomRequest req) {
        Room room = loadForUpdate(id);
        staffScope.require(room);
        String code = req.roomCode().trim();
        String building = buildingOf(req.building(), code);
        staffScope.requireBuilding(building);
        if (!code.equalsIgnoreCase(room.getRoomCode()) && roomRepository.existsByRoomCodeIgnoreCaseAndIdNot(code, id)) {
            throw BusinessException.conflict("Mã phòng " + code + " đã tồn tại");
        }
        long occupied = assignmentRepository.countByRoomIdAndStatus(id, AssignmentStatus.ACTIVE);
        if (req.capacity() < occupied) {
            throw BusinessException.badRequest("Không được giảm sức chứa (" + req.capacity()
                    + ") xuống thấp hơn số sinh viên đang ở (" + occupied + ")");
        }
        room.setRoomCode(code);
        room.setBuilding(building);
        room.setRoomName(StringUtils.hasText(req.roomName()) ? req.roomName().trim() : "Phòng " + code);
        room.setRoomType(clean(req.roomType()));
        room.setFloorNumber(req.floorNumber());
        room.setCapacity(req.capacity());
        room.setDescription(clean(req.description()));
        room.setUpdatedAt(LocalDateTime.now(clock));
        occupancyService.refreshStatus(room);
        return toResponse(room, occupied);
    }

    @Transactional
    public RoomResponse changeStatus(Long id, RoomStatus status) {
        Room room = loadForUpdate(id);
        staffScope.require(room);
        long occupied = assignmentRepository.countByRoomIdAndStatus(id, AssignmentStatus.ACTIVE);
        if (status == RoomStatus.MAINTENANCE || status == RoomStatus.INACTIVE) {
            if (occupied > 0) {
                throw BusinessException.badRequest("Phòng đang có " + occupied
                        + " sinh viên cư trú, cần chuyển hoặc trả phòng trước khi đổi trạng thái");
            }
            room.setStatus(status);
        } else {
            room.setStatus(occupied > 0 ? RoomStatus.OCCUPIED : RoomStatus.EMPTY);
        }
        room.setUpdatedAt(LocalDateTime.now(clock));
        return toResponse(room, occupied);
    }

    @Transactional
    public DeleteResult delete(Long id) {
        Room room = loadForUpdate(id);
        staffScope.require(room);
        long occupied = assignmentRepository.countByRoomIdAndStatus(id, AssignmentStatus.ACTIVE);
        if (occupied > 0) {
            throw BusinessException.conflict("Phòng đang có " + occupied + " sinh viên cư trú, không thể xóa");
        }

        boolean hasHistory = assignmentRepository.existsByRoomId(id)
                || registrationRepository.existsByPreferredRoomId(id)
                || utilityReadingRepository.existsByRoomId(id)
                || maintenanceRepository.existsByRoomId(id);

        if (hasHistory) {
            room.setStatus(RoomStatus.INACTIVE);
            room.setUpdatedAt(LocalDateTime.now(clock));
            return new DeleteResult(room.getId(), room.getRoomCode(), false, RoomStatus.INACTIVE,
                    "Phòng có dữ liệu lịch sử cần bảo toàn nên được chuyển sang trạng thái ngừng sử dụng (INACTIVE)");
        }

        roomRepository.delete(room);
        return new DeleteResult(id, room.getRoomCode(), true, null, "Đã xóa phòng thành công");
    }

    /** Tòa nhập tay, hoặc mặc định là chữ cái đầu của mã phòng (A101 -> A). */
    private static String buildingOf(String building, String roomCode) {
        if (StringUtils.hasText(building)) return building.trim().toUpperCase(Locale.ROOT);
        return roomCode.substring(0, 1).toUpperCase(Locale.ROOT);
    }

    private Room load(Long id) {
        return roomRepository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy phòng"));
    }

    private Room loadForUpdate(Long id) {
        return roomRepository.findByIdForUpdate(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy phòng"));
    }

    private RoomResponse toResponse(Room r, long occupied) {
        long free = r.acceptsResidents() ? Math.max(0, r.getCapacity() - occupied) : 0;
        return new RoomResponse(r.getId(), r.getRoomCode(), r.getRoomName(), r.getBuilding(), r.getRoomType(),
                r.getFloorNumber(), r.getCapacity(), occupied, free, r.getStatus(), r.getDescription(),
                r.getCreatedAt(), r.getUpdatedAt(), priceService.priceOf(r.getRoomType()));
    }

    private boolean contains(String value, String q) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(q);
    }

    private String normalizeLower(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String clean(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
