package vn.edu.ktx.dms.registration;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.domain.*;
import vn.edu.ktx.dms.registration.RegistrationDtos.*;
import vn.edu.ktx.dms.repository.*;
import vn.edu.ktx.dms.room.RoomOccupancyService;
import vn.edu.ktx.dms.security.AccountPrincipal;
import vn.edu.ktx.dms.security.CurrentUser;
import vn.edu.ktx.dms.security.StaffScope;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class RoomAssignmentService {

    private final RoomAssignmentRepository assignmentRepository;
    private final RoomRegistrationRepository registrationRepository;
    private final ContractRepository contractRepository;
    private final StudentRepository studentRepository;
    private final RoomRepository roomRepository;
    private final RoomOccupancyService occupancyService;
    private final CurrentUser currentUser;
    private final vn.edu.ktx.dms.notification.NotificationService notifications;
    private final StaffScope staffScope;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<AssignmentResponse> list(AssignmentStatus status, Long studentId, Long roomId, String keyword) {
        AccountPrincipal user = currentUser.get();
        List<RoomAssignment> assignments = user.isStudent()
                ? assignmentRepository.findByStudentIdDetailed(currentUser.requireStudentId())
                : assignmentRepository.findAllDetailed();
        String q = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        java.util.Set<String> scope = staffScope.buildings();
        java.util.Set<Long> studentsWithActiveContract = new java.util.HashSet<>(
                contractRepository.findStudentIdsWithStatus(List.of(ContractStatus.ACTIVE)));
        return assignments.stream()
                .filter(a -> StaffScope.allows(scope, a.getRoom()))
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> user.isStudent() || studentId == null || studentId.equals(a.getStudent().getId()))
                .filter(a -> roomId == null || roomId.equals(a.getRoom().getId()))
                .filter(a -> q.isEmpty()
                        || a.getStudent().getStudentCode().toLowerCase(Locale.ROOT).contains(q)
                        || a.getStudent().getFullName().toLowerCase(Locale.ROOT).contains(q)
                        || a.getRoom().getRoomCode().toLowerCase(Locale.ROOT).contains(q))
                .map(a -> toResponse(a, studentsWithActiveContract.contains(a.getStudent().getId())))
                .toList();
    }

    @Transactional
    public AssignmentResponse assign(AssignRequest req) {
        RoomAssignment saved = assignInternal(req.studentId(), req.roomId(), null, req.startDate(), req.reason());
        // Nếu sinh viên có yêu cầu đăng ký đang PENDING, tự động chuyển sang APPROVED
        LocalDateTime now = LocalDateTime.now(clock);
        Account reviewer = currentUser.accountRef();
        for (RoomRegistration reg : registrationRepository.findByStudentIdAndStatus(req.studentId(), RegistrationStatus.PENDING)) {
            reg.setStatus(RegistrationStatus.APPROVED);
            reg.setReviewedBy(reviewer);
            reg.setReviewedAt(now);
            if (saved.getRegistrationId() == null) {
                saved.setRegistrationId(reg.getId());
            }
        }
        notifications.toStudent(req.studentId(), "ASSIGNMENT_NEW", "Bạn đã được xếp phòng",
                "Phòng " + saved.getRoom().getRoomCode() + " từ ngày " + saved.getStartDate(), "registrations.html?tab=assignments");
        return toResponse(saved);
    }

    @Transactional
    public RoomAssignment assignInternal(Long studentId, Long roomId, Long registrationId,
                                         LocalDate startDate, String reason) {
        Student student = studentRepository.findByIdForUpdate(studentId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy sinh viên"));
        if (student.getStatus() != StudentStatus.ACTIVE) {
            throw BusinessException.badRequest("Hồ sơ sinh viên " + student.getStudentCode() + " đã ngừng hoạt động");
        }
        if (assignmentRepository.existsByStudentIdAndStatus(studentId, AssignmentStatus.ACTIVE)) {
            throw BusinessException.conflict("Sinh viên " + student.getStudentCode()
                    + " đã có phòng đang cư trú, vui lòng dùng chức năng chuyển phòng");
        }

        Room room = roomRepository.findByIdForUpdate(roomId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy phòng"));
        staffScope.require(room);
        ensureRoomAvailable(room);

        LocalDate effectiveStart = startDate != null ? startDate : LocalDate.now(clock);
        RoomAssignment assignment = new RoomAssignment();
        assignment.setStudent(student);
        assignment.setRoom(room);
        assignment.setRegistrationId(registrationId);
        assignment.setAssignedBy(currentUser.accountRef());
        assignment.setStartDate(effectiveStart);
        assignment.setStatus(AssignmentStatus.ACTIVE);
        assignment.setReason(StringUtils.hasText(reason) ? reason.trim() : "Phân phòng ký túc xá");
        assignment.setCreatedAt(LocalDateTime.now(clock));

        RoomAssignment saved = assignmentRepository.saveAndFlush(assignment);
        occupancyService.refreshStatus(room);
        return saved;
    }

    @Transactional
    public AssignmentResponse transfer(TransferRequest req) {
        Student student = studentRepository.findByIdForUpdate(req.studentId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy sinh viên"));
        RoomAssignment current = assignmentRepository.findByStudentIdAndStatus(student.getId(), AssignmentStatus.ACTIVE)
                .orElseThrow(() -> BusinessException.badRequest("Sinh viên " + student.getStudentCode() + " hiện chưa có phòng cư trú"));

        Long oldRoomId = current.getRoom().getId();
        Long newRoomId = req.newRoomId();
        if (oldRoomId.equals(newRoomId)) {
            throw BusinessException.badRequest("Phòng mới phải khác phòng hiện tại");
        }

        // Khóa 2 phòng theo thứ tự id tăng dần để tránh deadlock khi thao tác đồng thời
        Room oldRoom;
        Room newRoom;
        if (oldRoomId < newRoomId) {
            oldRoom = lockRoom(oldRoomId);
            newRoom = lockRoom(newRoomId);
        } else {
            newRoom = lockRoom(newRoomId);
            oldRoom = lockRoom(oldRoomId);
        }
        staffScope.require(oldRoom);
        staffScope.require(newRoom);
        ensureRoomAvailable(newRoom);

        LocalDate transferDate = req.transferDate() != null ? req.transferDate() : LocalDate.now(clock);
        if (transferDate.isBefore(current.getStartDate())) {
            throw BusinessException.badRequest("Ngày chuyển phòng không được trước ngày bắt đầu cư trú hiện tại (" + current.getStartDate() + ")");
        }

        current.setStatus(AssignmentStatus.ENDED);
        current.setEndDate(transferDate);
        assignmentRepository.saveAndFlush(current);

        Contract linkedContract = current.getContract();
        if (linkedContract != null
                && linkedContract.getStatus() != ContractStatus.DRAFT
                && linkedContract.getStatus() != ContractStatus.ACTIVE) {
            linkedContract = null;
        }
        RoomAssignment next = new RoomAssignment();
        next.setContract(linkedContract);
        next.setStudent(student);
        next.setRoom(newRoom);
        next.setRegistrationId(null);
        next.setAssignedBy(currentUser.accountRef());
        next.setStartDate(transferDate);
        next.setStatus(AssignmentStatus.ACTIVE);
        next.setReason("Chuyển từ phòng " + oldRoom.getRoomCode() + ": " + req.reason().trim());
        next.setCreatedAt(LocalDateTime.now(clock));

        RoomAssignment saved = assignmentRepository.saveAndFlush(next);
        occupancyService.refreshStatus(oldRoom);
        occupancyService.refreshStatus(newRoom);
        notifications.toStudent(student.getId(), "ASSIGNMENT_TRANSFER", "Bạn được chuyển phòng",
                "Từ phòng " + oldRoom.getRoomCode() + " sang phòng " + newRoom.getRoomCode() + " từ ngày " + transferDate,
                "registrations.html?tab=assignments");
        return toResponse(saved);
    }

    @Transactional
    public AssignmentResponse checkout(CheckoutRequest req) {
        Student student = studentRepository.findByIdForUpdate(req.studentId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy sinh viên"));
        RoomAssignment current = assignmentRepository.findByStudentIdAndStatus(student.getId(), AssignmentStatus.ACTIVE)
                .orElseThrow(() -> BusinessException.badRequest("Sinh viên " + student.getStudentCode() + " hiện không cư trú tại ký túc xá"));

        Room room = lockRoom(current.getRoom().getId());
        staffScope.require(room);
        contractRepository.findFirstByStudentIdAndStatus(student.getId(), ContractStatus.ACTIVE)
                .ifPresent(activeContract -> {
                    throw BusinessException.badRequest("Sinh viên đang có hợp đồng hiệu lực ("
                            + activeContract.getContractCode()
                            + "), vui lòng kết thúc hợp đồng ở mục Hợp đồng để trả phòng");
                });
        LocalDate endDate = req.endDate() != null ? req.endDate() : LocalDate.now(clock);
        if (endDate.isBefore(current.getStartDate())) {
            throw BusinessException.badRequest("Ngày trả phòng không được trước ngày bắt đầu cư trú (" + current.getStartDate() + ")");
        }

        current.setStatus(AssignmentStatus.ENDED);
        current.setEndDate(endDate);
        if (StringUtils.hasText(req.reason())) {
            current.setReason(req.reason().trim());
        }
        assignmentRepository.saveAndFlush(current);
        occupancyService.refreshStatus(room);
        notifications.toStudent(student.getId(), "ASSIGNMENT_END", "Đã ghi nhận trả phòng",
                "Phòng " + room.getRoomCode() + ", ngày trả " + endDate, "registrations.html?tab=assignments");
        return toResponse(current);
    }

    public void ensureRoomAvailable(Room room) {
        if (!room.acceptsResidents()) {
            throw BusinessException.badRequest("Phòng " + room.getRoomCode() + " đang bảo trì hoặc ngừng sử dụng, không thể phân phòng");
        }
        long occupied = assignmentRepository.countByRoomIdAndStatus(room.getId(), AssignmentStatus.ACTIVE);
        if (occupied >= room.getCapacity()) {
            throw BusinessException.conflict("Phòng " + room.getRoomCode() + " đã đủ sức chứa (" + occupied + "/" + room.getCapacity() + ")");
        }
    }

    private Room lockRoom(Long roomId) {
        return roomRepository.findByIdForUpdate(roomId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy phòng"));
    }

    private AssignmentResponse toResponse(RoomAssignment a) {
        boolean hasActive = contractRepository.existsByStudentIdAndStatus(a.getStudent().getId(), ContractStatus.ACTIVE);
        return toResponse(a, hasActive);
    }

    private AssignmentResponse toResponse(RoomAssignment a, boolean hasActiveContract) {
        Contract c = a.getContract();
        Account assigner = a.getAssignedBy();
        return new AssignmentResponse(
                a.getId(),
                c == null ? null : c.getId(),
                c == null ? null : c.getContractCode(),
                c == null ? null : c.getStatus(),
                hasActiveContract,
                a.getStudent().getId(),
                a.getStudent().getStudentCode(),
                a.getStudent().getFullName(),
                a.getRoom().getId(),
                a.getRoom().getRoomCode(),
                a.getRoom().getRoomName(),
                a.getRegistrationId(),
                assigner == null ? null : assigner.getFullName(),
                a.getStartDate(),
                a.getEndDate(),
                a.getStatus(),
                a.getReason(),
                a.getCreatedAt());
    }
}
