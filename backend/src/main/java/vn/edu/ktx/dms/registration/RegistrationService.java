package vn.edu.ktx.dms.registration;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.domain.*;
import vn.edu.ktx.dms.registration.RegistrationDtos.*;
import vn.edu.ktx.dms.repository.*;
import vn.edu.ktx.dms.security.AccountPrincipal;
import vn.edu.ktx.dms.security.CurrentUser;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RegistrationService {

    private final RoomRegistrationRepository registrationRepository;
    private final RoomAssignmentRepository assignmentRepository;
    private final StudentRepository studentRepository;
    private final RoomRepository roomRepository;
    private final RoomAssignmentService assignmentService;
    private final CurrentUser currentUser;
    private final vn.edu.ktx.dms.notification.NotificationService notifications;
    private final vn.edu.ktx.dms.security.StaffScope staffScope;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<RegistrationResponse> list(RegistrationStatus status, String keyword) {
        AccountPrincipal user = currentUser.get();
        List<RoomRegistration> list = user.isStudent()
                ? registrationRepository.findByStudentIdDetailed(currentUser.requireStudentId())
                : registrationRepository.findAllDetailed();

        List<Long> regIds = list.stream().map(RoomRegistration::getId).toList();
        Map<Long, Room> assignedRoomByReg = regIds.isEmpty()
                ? Map.of()
                : assignmentRepository.findByRegistrationIdIn(regIds).stream()
                .collect(Collectors.toMap(RoomAssignment::getRegistrationId, RoomAssignment::getRoom, (a, b) -> a));

        String q = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        // Hàng chờ duyệt: đơn chờ trước, trong đó diện ưu tiên cao xét trước, cùng diện thì gửi sớm xét trước.
        java.util.Comparator<RoomRegistration> queue = java.util.Comparator
                .comparing((RoomRegistration r) -> r.getStatus() == RegistrationStatus.PENDING ? 0 : 1)
                .thenComparing(r -> r.getStatus() == RegistrationStatus.PENDING ? PriorityGroup.rankOf(r.getStudent().getPriorityGroup()) : 0)
                .thenComparing(r -> r.getStatus() == RegistrationStatus.PENDING ? r.getRegisteredAt() : LocalDateTime.MIN)
                .thenComparing(RoomRegistration::getRegisteredAt, java.util.Comparator.reverseOrder());
        java.util.Set<String> scope = staffScope.buildings();
        return list.stream()
                .filter(r -> vn.edu.ktx.dms.security.StaffScope.allows(scope, r.getPreferredRoom()))
                .sorted(user.isStudent() ? java.util.Comparator.comparing(RoomRegistration::getRegisteredAt).reversed() : queue)
                .filter(r -> status == null || r.getStatus() == status)
                .filter(r -> q.isEmpty()
                        || r.getStudent().getStudentCode().toLowerCase(Locale.ROOT).contains(q)
                        || r.getStudent().getFullName().toLowerCase(Locale.ROOT).contains(q)
                        || (r.getPreferredRoom() != null && r.getPreferredRoom().getRoomCode().toLowerCase(Locale.ROOT).contains(q)))
                .map(r -> toResponse(r, assignedRoomByReg.get(r.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RegistrationResponse> listPendingInScope() {
        java.util.Set<String> scope = staffScope.buildings();
        return registrationRepository.findAllDetailed().stream()
                .filter(r -> r.getStatus() == RegistrationStatus.PENDING)
                .filter(r -> vn.edu.ktx.dms.security.StaffScope.allows(scope, r.getPreferredRoom()))
                .map(r -> toResponse(r, null))
                .toList();
    }

    @Transactional
    public RegistrationResponse create(CreateRegistrationRequest req) {
        Long studentId = currentUser.requireStudentId();
        Student student = studentRepository.findByIdForUpdate(studentId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy hồ sơ sinh viên"));
        if (student.getStatus() != StudentStatus.ACTIVE) {
            throw BusinessException.badRequest("Hồ sơ sinh viên đã ngừng hoạt động, không thể đăng ký phòng");
        }
        if (assignmentRepository.existsByStudentIdAndStatus(studentId, AssignmentStatus.ACTIVE)) {
            throw BusinessException.conflict("Bạn đã có phòng đang cư trú, không thể gửi yêu cầu đăng ký mới");
        }
        if (registrationRepository.existsByStudentIdAndStatus(studentId, RegistrationStatus.PENDING)) {
            throw BusinessException.conflict("Bạn đã có một yêu cầu đăng ký đang chờ xét duyệt");
        }

        Room preferred = null;
        if (req != null && req.preferredRoomId() != null) {
            preferred = roomRepository.findById(req.preferredRoomId())
                    .orElseThrow(() -> BusinessException.notFound("Không tìm thấy phòng mong muốn"));
            assignmentService.ensureRoomAvailable(preferred);
        }

        RoomRegistration registration = new RoomRegistration();
        registration.setStudent(student);
        registration.setPreferredRoom(preferred);
        registration.setStatus(RegistrationStatus.PENDING);
        registration.setRegisteredAt(LocalDateTime.now(clock));
        registrationRepository.save(registration);
        notifications.toBuildingTeam(preferred == null ? null : preferred.getBuilding(), "REGISTRATION_NEW",
                "Đăng ký ở mới chờ duyệt",
                student.getFullName() + " (" + student.getStudentCode() + ")"
                        + (preferred == null ? " gửi đăng ký ở, chưa chọn phòng" : " đăng ký phòng " + preferred.getRoomCode()),
                "registrations.html?id=" + registration.getId());
        return toResponse(registration, null);
    }

    @Transactional
    public RegistrationResponse cancel(Long id) {
        Long studentId = currentUser.requireStudentId();
        RoomRegistration registration = registrationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy yêu cầu đăng ký"));
        if (!registration.getStudent().getId().equals(studentId)) {
            throw BusinessException.forbidden("Bạn chỉ được hủy yêu cầu đăng ký của chính mình");
        }
        if (registration.getStatus() != RegistrationStatus.PENDING) {
            throw BusinessException.badRequest("Chỉ có thể hủy yêu cầu đăng ký đang ở trạng thái chờ duyệt");
        }
        registration.setStatus(RegistrationStatus.CANCELLED);
        return toResponse(registration, null);
    }

    @Transactional
    public RegistrationResponse approve(Long id, ApproveRequest req) {
        RoomRegistration registration = registrationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy yêu cầu đăng ký"));
        if (registration.getStatus() != RegistrationStatus.PENDING) {
            throw BusinessException.conflict("Yêu cầu đăng ký đã được xử lý (trạng thái: " + registration.getStatus() + ")");
        }
        if (registration.getPreferredRoom() != null) staffScope.require(registration.getPreferredRoom());

        Long targetRoomId = (req != null && req.roomId() != null)
                ? req.roomId()
                : (registration.getPreferredRoom() != null ? registration.getPreferredRoom().getId() : null);
        if (targetRoomId == null) {
            throw BusinessException.badRequest("Yêu cầu không có phòng mong muốn, vui lòng chọn phòng để phân");
        }

        String reason = (req != null && req.reason() != null && !req.reason().isBlank())
                ? req.reason().trim()
                : "Phân phòng theo đăng ký #" + registration.getId();
        RoomAssignment assignment = assignmentService.assignInternal(
                registration.getStudent().getId(),
                targetRoomId,
                registration.getId(),
                req == null ? null : req.startDate(),
                reason);

        registration.setStatus(RegistrationStatus.APPROVED);
        registration.setReviewedBy(currentUser.accountRef());
        registration.setReviewedAt(LocalDateTime.now(clock));
        notifications.toStudent(registration.getStudent().getId(), "REGISTRATION_APPROVED", "Đăng ký ở đã được duyệt",
                "Bạn được xếp vào phòng " + assignment.getRoom().getRoomCode() + " từ ngày " + assignment.getStartDate(),
                "registrations.html?id=" + registration.getId());
        return toResponse(registration, assignment.getRoom());
    }

    @Transactional
    public RegistrationResponse reject(Long id, RejectRequest req) {
        RoomRegistration registration = registrationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy yêu cầu đăng ký"));
        if (registration.getStatus() != RegistrationStatus.PENDING) {
            throw BusinessException.conflict("Yêu cầu đăng ký đã được xử lý (trạng thái: " + registration.getStatus() + ")");
        }
        if (registration.getPreferredRoom() != null) staffScope.require(registration.getPreferredRoom());
        registration.setStatus(RegistrationStatus.REJECTED);
        registration.setRejectionReason(req.reason().trim());
        registration.setReviewedBy(currentUser.accountRef());
        registration.setReviewedAt(LocalDateTime.now(clock));
        notifications.toStudent(registration.getStudent().getId(), "REGISTRATION_REJECTED", "Đăng ký ở bị từ chối",
                "Lý do: " + req.reason().trim(), "registrations.html?id=" + registration.getId());
        return toResponse(registration, null);
    }

    private RegistrationResponse toResponse(RoomRegistration r, Room assignedRoom) {
        Student s = r.getStudent();
        Room pref = r.getPreferredRoom();
        Account reviewer = r.getReviewedBy();
        return new RegistrationResponse(
                r.getId(), s.getId(), s.getStudentCode(), s.getFullName(), s.getClassName(),
                pref == null ? null : pref.getId(),
                pref == null ? null : pref.getRoomCode(),
                pref == null ? null : pref.getRoomName(),
                r.getStatus(), r.getRegisteredAt(),
                reviewer == null ? null : reviewer.getFullName(),
                r.getReviewedAt(), r.getRejectionReason(),
                assignedRoom == null ? null : assignedRoom.getId(),
                assignedRoom == null ? null : assignedRoom.getRoomCode(),
                s.getPriorityGroup(), s.getPriorityGroup() == null ? null : s.getPriorityGroup().label());
    }
}
