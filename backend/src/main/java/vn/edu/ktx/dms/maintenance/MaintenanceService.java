package vn.edu.ktx.dms.maintenance;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.domain.*;
import vn.edu.ktx.dms.maintenance.MaintenanceDtos.*;
import vn.edu.ktx.dms.repository.*;
import vn.edu.ktx.dms.security.AccountPrincipal;
import vn.edu.ktx.dms.security.CurrentUser;
import vn.edu.ktx.dms.security.StaffScope;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class MaintenanceService {

    private static final DateTimeFormatter CODE_DATE = DateTimeFormatter.ofPattern("yyMMdd");

    private final MaintenanceRequestRepository requestRepository;
    private final MaintenanceRequestHistoryRepository historyRepository;
    private final StudentRepository studentRepository;
    private final AccountRepository accountRepository;
    private final RoomAssignmentRepository assignmentRepository;
    private final CurrentUser currentUser;
    private final vn.edu.ktx.dms.notification.NotificationService notifications;
    private final StaffScope staffScope;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<RequestResponse> list(RequestStatus status, RequestCategory category, String keyword,
                                      LocalDate from, LocalDate to, boolean mineOnly) {
        AccountPrincipal user = currentUser.get();
        List<MaintenanceRequest> requests = user.isStudent()
                ? requestRepository.findByStudentIdDetailed(currentUser.requireStudentId())
                : requestRepository.findAllDetailed();
        String q = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        java.util.Set<String> scope = staffScope.buildings();
        return requests.stream()
                .filter(r -> StaffScope.allows(scope, r.getRoom()))
                .filter(r -> status == null || r.getStatus() == status)
                .filter(r -> category == null || r.getCategory() == category)
                .filter(r -> from == null || !r.getCreatedAt().toLocalDate().isBefore(from))
                .filter(r -> to == null || !r.getCreatedAt().toLocalDate().isAfter(to))
                .filter(r -> !mineOnly || (r.getAssignedTo() != null && r.getAssignedTo().getId().equals(user.accountId())))
                .filter(r -> q.isEmpty()
                        || r.getRequestCode().toLowerCase(Locale.ROOT).contains(q)
                        || r.getRoom().getRoomCode().toLowerCase(Locale.ROOT).contains(q)
                        || r.getTitle().toLowerCase(Locale.ROOT).contains(q)
                        || r.getStudent().getFullName().toLowerCase(Locale.ROOT).contains(q)
                        || r.getStudent().getStudentCode().toLowerCase(Locale.ROOT).contains(q))
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public RequestDetail detail(Long id) {
        MaintenanceRequest request = requestRepository.findDetailById(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy yêu cầu"));
        AccountPrincipal user = currentUser.get();
        if (user.isStudent() && !request.getStudent().getId().equals(user.studentId())) {
            throw BusinessException.forbidden("Bạn chỉ được xem yêu cầu do chính mình gửi");
        }
        staffScope.require(request.getRoom());
        List<HistoryResponse> history = historyRepository.findByRequestId(id).stream()
                .map(h -> new HistoryResponse(h.getId(), h.getUpdatedBy().getFullName(), h.getOldStatus(),
                        h.getNewStatus(), h.getNote(), h.getCreatedAt()))
                .toList();
        return new RequestDetail(toResponse(request), history);
    }

    @Transactional
    public RequestResponse create(CreateRequest req) {
        Long studentId = currentUser.requireStudentId();
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy hồ sơ sinh viên"));
        if (student.getStatus() != StudentStatus.ACTIVE) {
            throw BusinessException.badRequest("Hồ sơ sinh viên đã ngừng hoạt động");
        }
        RoomAssignment assignment = assignmentRepository.findByStudentIdAndStatus(studentId, AssignmentStatus.ACTIVE)
                .orElseThrow(() -> BusinessException.badRequest("Bạn chưa có phòng đang cư trú nên chưa thể gửi yêu cầu sửa chữa"));

        MaintenanceRequest request = new MaintenanceRequest();
        request.setRequestCode(nextCode());
        request.setStudent(student);
        request.setRoom(assignment.getRoom());
        request.setTitle(req.title().trim());
        request.setCategory(req.category());
        request.setDescription(req.description().trim());
        request.setImageUrl(StringUtils.hasText(req.imageUrl()) ? req.imageUrl().trim() : null);
        request.setStatus(RequestStatus.PENDING);
        requestRepository.save(request);
        record(request, null, RequestStatus.PENDING, "Sinh viên gửi yêu cầu");
        notifications.toBuildingTeam(request.getRoom().getBuilding(), "REQUEST_NEW", "Sự cố mới: " + request.getTitle(),
                request.getRequestCode() + " · phòng " + request.getRoom().getRoomCode() + " · " + student.getFullName(), link(request));
        return toResponse(request);
    }

    @Transactional
    public RequestResponse accept(Long id, AcceptRequest req) {
        MaintenanceRequest request = lock(id);
        requireStatus(request, RequestStatus.PENDING, "Chỉ tiếp nhận được yêu cầu đang chờ tiếp nhận");
        AccountPrincipal user = currentUser.get();
        if (!user.isAdmin() && req.assignedTo() != null && !req.assignedTo().equals(user.accountId())) {
            throw BusinessException.forbidden("Nhân viên chỉ được tiếp nhận yêu cầu cho chính mình; phân công cho người khác do quản trị viên thực hiện");
        }
        if (user.isAdmin() && req.assignedTo() == null) {
            throw BusinessException.badRequest("Quản trị viên giao việc: vui lòng chọn nhân viên phụ trách");
        }
        Account assignee = req.assignedTo() == null ? currentUser.accountRef() : loadStaff(req.assignedTo());
        requireCovers(assignee, request.getRoom());
        request.setPriority(req.priority());
        request.setAssignedTo(assignee);
        request.setStatus(RequestStatus.IN_PROGRESS);
        String note = "Tiếp nhận, ưu tiên " + req.priority() + ", phân công " + staffName(assignee)
                + (StringUtils.hasText(req.note()) ? ". " + req.note().trim() : "");
        record(request, RequestStatus.PENDING, RequestStatus.IN_PROGRESS, note);
        notifyStudent(request, "REQUEST_ACCEPTED", "Yêu cầu đã được tiếp nhận", staffName(assignee) + " phụ trách xử lý");
        notifications.toAccount(assignee.getId(), "REQUEST_ASSIGNED", "Bạn được giao xử lý sự cố",
                request.getRequestCode() + " · " + request.getTitle() + " · phòng " + request.getRoom().getRoomCode(), link(request));
        return toResponse(request);
    }

    @Transactional
    public RequestResponse reject(Long id, RejectRequest req) {
        MaintenanceRequest request = lock(id);
        requireStatus(request, RequestStatus.PENDING, "Chỉ từ chối được yêu cầu đang chờ tiếp nhận");
        request.setStatus(RequestStatus.REJECTED);
        request.setRejectionReason(req.reason().trim());
        record(request, RequestStatus.PENDING, RequestStatus.REJECTED, req.reason().trim());
        notifyStudent(request, "REQUEST_REJECTED", "Yêu cầu bị từ chối", "Lý do: " + req.reason().trim());
        return toResponse(request);
    }

    @Transactional
    public RequestResponse progress(Long id, ProgressRequest req) {
        MaintenanceRequest request = lock(id);
        requireStatus(request, RequestStatus.IN_PROGRESS, "Chỉ cập nhật tiến độ cho yêu cầu đang xử lý");
        requireAssigneeOrAdmin(request);
        record(request, RequestStatus.IN_PROGRESS, RequestStatus.IN_PROGRESS, req.note().trim());
        request.setUpdatedAt(LocalDateTime.now(clock));
        notifyStudent(request, "REQUEST_PROGRESS", "Cập nhật tiến độ sửa chữa", req.note().trim());
        return toResponse(request);
    }

    @Transactional
    public RequestResponse resolve(Long id, ResolveRequest req) {
        MaintenanceRequest request = lock(id);
        requireStatus(request, RequestStatus.IN_PROGRESS, "Chỉ hoàn tất được yêu cầu đang xử lý");
        requireAssigneeOrAdmin(request);
        request.setStatus(RequestStatus.RESOLVED);
        request.setResolutionNote(req.resolutionNote().trim());
        request.setResolvedAt(LocalDateTime.now(clock));
        record(request, RequestStatus.IN_PROGRESS, RequestStatus.RESOLVED, req.resolutionNote().trim());
        notifyStudent(request, "REQUEST_RESOLVED", "Sự cố đã được xử lý xong", req.resolutionNote().trim());
        return toResponse(request);
    }

    @Transactional
    public RequestResponse reassign(Long id, ReassignRequest req) {
        MaintenanceRequest request = lock(id);
        requireStatus(request, RequestStatus.IN_PROGRESS, "Chỉ đổi người phụ trách khi yêu cầu đang xử lý");
        requireAssigneeOrAdmin(request);
        Account assignee = loadStaff(req.assignedTo());
        requireCovers(assignee, request.getRoom());
        String oldName = staffName(request.getAssignedTo());
        request.setAssignedTo(assignee);
        String note = "Đổi người phụ trách: " + oldName + " → " + staffName(assignee)
                + (StringUtils.hasText(req.note()) ? ". " + req.note().trim() : "");
        record(request, RequestStatus.IN_PROGRESS, RequestStatus.IN_PROGRESS, note);
        notifications.toAccount(assignee.getId(), "REQUEST_ASSIGNED", "Bạn được giao xử lý sự cố",
                request.getRequestCode() + " · " + request.getTitle() + " · phòng " + request.getRoom().getRoomCode(), link(request));
        notifyStudent(request, "REQUEST_REASSIGNED", "Đổi người phụ trách yêu cầu", staffName(assignee) + " tiếp tục xử lý");
        return toResponse(request);
    }

    @Transactional
    public RequestResponse cancel(Long id) {
        MaintenanceRequest request = lock(id);
        if (!request.getStudent().getId().equals(currentUser.get().studentId())) {
            throw BusinessException.forbidden("Bạn chỉ được hủy yêu cầu do chính mình gửi");
        }
        requireStatus(request, RequestStatus.PENDING, "Chỉ hủy được yêu cầu chưa được tiếp nhận");
        request.setStatus(RequestStatus.CANCELLED);
        record(request, RequestStatus.PENDING, RequestStatus.CANCELLED, "Sinh viên hủy yêu cầu");
        return toResponse(request);
    }

    private MaintenanceRequest lock(Long id) {
        requestRepository.findByIdForUpdate(id).orElseThrow(() -> BusinessException.notFound("Không tìm thấy yêu cầu"));
        MaintenanceRequest request = requestRepository.findDetailById(id).orElseThrow();
        staffScope.require(request.getRoom());
        return request;
    }

    private void requireStatus(MaintenanceRequest request, RequestStatus expected, String message) {
        if (request.getStatus() != expected) throw BusinessException.badRequest(message);
    }

    private void requireAssigneeOrAdmin(MaintenanceRequest request) {
        AccountPrincipal user = currentUser.get();
        boolean isAssignee = request.getAssignedTo() != null && request.getAssignedTo().getId().equals(user.accountId());
        if (!user.isAdmin() && !isAssignee) {
            throw BusinessException.forbidden("Chỉ nhân viên được phân công hoặc quản trị viên mới được cập nhật yêu cầu này");
        }
    }

    private static String link(MaintenanceRequest r) {
        return "requests.html?id=" + r.getId();
    }

    private void notifyStudent(MaintenanceRequest r, String type, String title, String message) {
        notifications.toStudent(r.getStudent().getId(), type, title + " (" + r.getRequestCode() + ")", message, link(r));
    }

    /** Nhân viên được giao phải phụ trách tòa của phòng (nếu không, họ sẽ không mở được yêu cầu này). */
    private void requireCovers(Account assignee, Room room) {
        Account a = accountRepository.findById(assignee.getId()).orElseThrow();
        if (a.getRole() != AccountRole.STAFF) return;
        java.util.Set<String> scope = staffScope.buildingsOf(a.getId());
        if (!StaffScope.allows(scope, room)) {
            throw BusinessException.badRequest(a.getFullName() + " chỉ phụ trách tòa " + String.join(", ", scope)
                    + ", không thể giao sự cố ở phòng " + room.getRoomCode() + " (tòa " + room.getBuilding() + ")");
        }
    }

    private Account loadStaff(Long accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy nhân viên"));
        if (account.getRole() != AccountRole.STAFF || account.getStatus() != AccountStatus.ACTIVE) {
            throw BusinessException.badRequest("Người được phân công phải là nhân viên đang hoạt động");
        }
        return account;
    }

    private String staffName(Account account) {
        if (account == null) return "chưa có";
        return accountRepository.findById(account.getId()).map(Account::getFullName).orElse("#" + account.getId());
    }

    private String nextCode() {
        String prefix = "YC" + LocalDate.now(clock).format(CODE_DATE) + "-";
        long seq = requestRepository.count() + 1;
        String code;
        do {
            code = prefix + String.format("%04d", seq++);
        } while (requestRepository.existsByRequestCode(code));
        return code;
    }

    private void record(MaintenanceRequest request, RequestStatus oldStatus, RequestStatus newStatus, String note) {
        MaintenanceRequestHistory h = new MaintenanceRequestHistory();
        h.setRequest(request);
        h.setUpdatedBy(currentUser.accountRef());
        h.setOldStatus(oldStatus);
        h.setNewStatus(newStatus);
        h.setNote(note);
        h.setCreatedAt(LocalDateTime.now(clock));
        historyRepository.save(h);
    }

    private RequestResponse toResponse(MaintenanceRequest r) {
        Account assignee = r.getAssignedTo();
        return new RequestResponse(r.getId(), r.getRequestCode(), r.getStudent().getId(), r.getStudent().getStudentCode(),
                r.getStudent().getFullName(), r.getRoom().getId(), r.getRoom().getRoomCode(), r.getTitle(), r.getCategory(),
                r.getDescription(), r.getImageUrl(), r.getPriority(), r.getStatus(),
                assignee == null ? null : assignee.getId(), assignee == null ? null : staffName(assignee),
                r.getResolutionNote(), r.getRejectionReason(), r.getResolvedAt(), r.getCreatedAt(), r.getUpdatedAt());
    }
}
