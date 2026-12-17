package vn.edu.ktx.dms.student;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vn.edu.ktx.dms.auth.AccountService;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.common.Usernames;
import vn.edu.ktx.dms.domain.*;
import vn.edu.ktx.dms.priority.PriorityRequestService;
import vn.edu.ktx.dms.repository.*;
import vn.edu.ktx.dms.security.AccountPrincipal;
import vn.edu.ktx.dms.security.CurrentUser;
import vn.edu.ktx.dms.security.StaffScope;
import vn.edu.ktx.dms.student.StudentDtos.*;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StudentService {

    private final StudentRepository studentRepository;
    private final vn.edu.ktx.dms.notification.NotificationService notifications;
    private final AccountRepository accountRepository;
    private final ApprovalRequestRepository approvalRepository;
    private final RoomAssignmentRepository assignmentRepository;
    private final RoomRegistrationRepository registrationRepository;
    private final ContractRepository contractRepository;
    private final InvoiceRepository invoiceRepository;
    private final MaintenanceRequestRepository maintenanceRepository;
    private final PriorityRequestService priorityRequests;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;
    private final StaffScope staffScope;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<StudentResponse> list(String keyword, String faculty, String className,
                                      StudentStatus status, Boolean residing, Long roomId) {
        Map<Long, RoomAssignment> activeMap = activeAssignmentByStudent();
        String q = normalizeLower(keyword);
        String fac = normalizeLower(faculty);
        String cls = normalizeLower(className);

        Set<String> scope = staffScope.buildings();
        Map<Long, String> buildingByStudent = scope == null ? Map.of() : staffScope.buildingByStudent();
        return studentRepository.findAllWithAccount().stream()
                .filter(s -> StaffScope.allowsStudent(scope, buildingByStudent, s.getId()))
                .filter(s -> status == null || s.getStatus() == status)
                .filter(s -> fac.isEmpty() || matchesExact(s.getFaculty(), fac))
                .filter(s -> cls.isEmpty() || matchesExact(s.getClassName(), cls))
                .filter(s -> q.isEmpty() || matchesKeyword(s, q))
                .filter(s -> {
                    RoomAssignment active = activeMap.get(s.getId());
                    if (residing != null && (active != null) != residing) return false;
                    if (roomId != null && (active == null || !roomId.equals(active.getRoom().getId()))) return false;
                    return true;
                })
                .map(s -> toResponse(s, activeMap.get(s.getId())))
                .toList();
    }

    /** Một đoạn danh sách sinh viên + số đang ở / chưa có phòng (theo từ khóa) cho bộ lọc. */
    @Transactional(readOnly = true)
    public vn.edu.ktx.dms.common.PageResult<StudentResponse> page(String keyword, StudentStatus status, Boolean residing,
                                                                  String building, int offset, int limit) {
        List<StudentResponse> base = list(keyword, null, null, status, null, null);
        String b = building == null ? "" : building.trim();
        Map<Long, RoomAssignment> active = b.isEmpty() ? Map.of() : activeAssignmentByStudent();
        long residingCount = base.stream().filter(s -> s.roomCode() != null).count();
        List<StudentResponse> rows = base.stream()
                .filter(s -> residing == null || (s.roomCode() != null) == residing)
                .filter(s -> {
                    if (b.isEmpty()) return true;
                    RoomAssignment a = active.get(s.id());
                    return a != null && b.equalsIgnoreCase(a.getRoom().getBuilding());
                })
                .toList();
        return vn.edu.ktx.dms.common.PageResult.slice(rows, offset, limit,
                Map.of("all", (long) base.size(), "residing", residingCount, "notResiding", base.size() - residingCount));
    }

    @Transactional(readOnly = true)
    public List<StudentResponse> listResidents(String keyword, Long roomId, String faculty, String className) {
        return list(keyword, faculty, className, null, true, roomId);
    }

    @Transactional(readOnly = true)
    public StudentResponse detail(Long id) {
        AccountPrincipal user = currentUser.get();
        if (user.isStudent() && !id.equals(user.studentId())) {
            throw BusinessException.forbidden("Bạn chỉ được xem thông tin hồ sơ của chính mình");
        }
        Student student = studentRepository.findDetailById(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy sinh viên"));
        staffScope.requireStudent(id);
        RoomAssignment active = assignmentRepository.findByStudentIdAndStatus(id, AssignmentStatus.ACTIVE).orElse(null);
        return toResponse(student, active);
    }

    @Transactional(readOnly = true)
    public StudentResponse me() {
        return detail(currentUser.requireStudentId());
    }

    @Transactional
    public StudentResponse updateMe(SelfUpdateRequest req) {
        Long studentId = currentUser.requireStudentId();
        Student student = studentRepository.findDetailById(studentId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy hồ sơ sinh viên"));
        student.setPhoneNumber(clean(req.phoneNumber()));
        student.setEmail(clean(req.email()));
        student.setAddress(clean(req.address()));
        student.setHometown(clean(req.hometown()));
        student.setEthnicity(clean(req.ethnicity()));
        student.setIdNumber(clean(req.idNumber()));
        student.setUpdatedAt(LocalDateTime.now(clock));
        RoomAssignment active = assignmentRepository.findByStudentIdAndStatus(studentId, AssignmentStatus.ACTIVE).orElse(null);
        return toResponse(student, active);
    }

    @Transactional
    public StudentResponse create(CreateRequest req) {
        String code = req.studentCode().trim();
        if (studentRepository.existsByStudentCodeIgnoreCase(code)) {
            throw BusinessException.conflict("Mã sinh viên " + code + " đã tồn tại");
        }

        Account account = null;
        boolean shouldCreateAccount = Boolean.TRUE.equals(req.createAccount())
                || StringUtils.hasText(req.username())
                || StringUtils.hasText(req.password());
        if (shouldCreateAccount) {
            String username = StringUtils.hasText(req.username())
                    ? req.username().trim()
                    : Usernames.fromCode(code);
            if (accountRepository.existsByUsernameIgnoreCase(username)) {
                throw BusinessException.conflict("Tên đăng nhập " + username + " đã tồn tại");
            }
            String rawPassword = StringUtils.hasText(req.password()) ? req.password() : AccountService.DEFAULT_STUDENT_PASSWORD;
            account = new Account();
            account.setUsername(username);
            account.setPasswordHash(passwordEncoder.encode(rawPassword));
            account.setFullName(req.fullName().trim());
            account.setRole(AccountRole.STUDENT);
            account.setStatus(AccountStatus.ACTIVE);
            account.setCreatedAt(LocalDateTime.now(clock));
            accountRepository.save(account);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        Student student = new Student();
        student.setStudentCode(code);
        student.setFullName(req.fullName().trim());
        student.setDateOfBirth(req.dateOfBirth());
        student.setGender(clean(req.gender()));
        student.setPhoneNumber(clean(req.phoneNumber()));
        student.setEmail(clean(req.email()));
        student.setClassName(clean(req.className()));
        student.setFaculty(clean(req.faculty()));
        student.setAddress(clean(req.address()));
        student.setHometown(clean(req.hometown()));
        student.setEthnicity(clean(req.ethnicity()));
        student.setIdNumber(clean(req.idNumber()));
        student.setPriorityGroup(req.priorityGroup());
        student.setStatus(StudentStatus.ACTIVE);
        student.setAccount(account);
        student.setCreatedAt(now);
        student.setUpdatedAt(now);
        studentRepository.save(student);
        return toResponse(student, null);
    }

    /**
     * Sinh viên tự đăng ký. Nếu nhà trường đã nhập hồ sơ (mã SV) mà chưa có tài khoản thì liên kết vào hồ sơ đó,
     * với điều kiện ngày sinh khớp; nếu chưa có hồ sơ thì tạo hồ sơ mới ở trạng thái hoạt động.
     */
    @Transactional
    public void signUp(SignUpRequest req) {
        String code = req.studentCode().trim().toUpperCase(Locale.ROOT);
        String username = req.username().trim();
        if (accountRepository.existsByUsernameIgnoreCase(username)) {
            throw BusinessException.conflict("Tên đăng nhập " + username + " đã được sử dụng");
        }
        Student student = studentRepository.findByStudentCodeIgnoreCase(code).orElse(null);
        if (student != null) {
            if (student.getAccount() != null) {
                throw BusinessException.conflict("Mã sinh viên " + code + " đã có tài khoản. Hãy đăng nhập hoặc liên hệ ban quản lý");
            }
            if (student.getDateOfBirth() == null || !student.getDateOfBirth().equals(req.dateOfBirth())) {
                throw BusinessException.badRequest("Ngày sinh không khớp với hồ sơ sinh viên " + code + " của nhà trường");
            }
            if (student.getStatus() != StudentStatus.ACTIVE) {
                throw BusinessException.badRequest("Hồ sơ sinh viên " + code + " đã ngừng hoạt động");
            }
        }
        LocalDateTime now = LocalDateTime.now(clock);
        Account account = new Account();
        account.setUsername(username);
        account.setPasswordHash(passwordEncoder.encode(req.password()));
        account.setFullName(student != null ? student.getFullName() : req.fullName().trim());
        account.setRole(AccountRole.STUDENT);
        account.setStatus(AccountStatus.ACTIVE);
        account.setCreatedAt(now);
        accountRepository.save(account);
        if (student == null) {
            student = new Student();
            student.setStudentCode(code);
            student.setFullName(req.fullName().trim());
            student.setDateOfBirth(req.dateOfBirth());
            student.setGender(clean(req.gender()));
            student.setClassName(clean(req.className()));
            student.setFaculty(clean(req.faculty()));
            student.setStatus(StudentStatus.ACTIVE);
            student.setCreatedAt(now);
        }
        student.setPhoneNumber(StringUtils.hasText(req.phoneNumber()) ? req.phoneNumber().trim() : student.getPhoneNumber());
        student.setEmail(req.email().trim());
        student.setAccount(account);
        student.setUpdatedAt(now);
        studentRepository.save(student);
        notifications.toAdmins("ACCOUNT_SIGNUP", "Sinh viên mới tạo tài khoản",
                student.getFullName() + " (" + student.getStudentCode() + ") vừa tự đăng ký tài khoản " + account.getUsername(),
                "students.html?q=" + student.getStudentCode());
    }

    @Transactional
    public StudentResponse update(Long id, UpdateRequest req) {
        Student student = studentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy sinh viên"));
        staffScope.requireStudent(id);

        if (StringUtils.hasText(req.studentCode())) {
            String code = req.studentCode().trim();
            if (!code.equalsIgnoreCase(student.getStudentCode())
                    && studentRepository.existsByStudentCodeIgnoreCaseAndIdNot(code, id)) {
                throw BusinessException.conflict("Mã sinh viên " + code + " đã tồn tại");
            }
            student.setStudentCode(code);
        }

        if (req.status() == StudentStatus.INACTIVE
                && assignmentRepository.existsByStudentIdAndStatus(id, AssignmentStatus.ACTIVE)) {
            throw BusinessException.badRequest("Sinh viên đang cư trú tại ký túc xá, cần kết thúc phân phòng trước khi ngừng hoạt động hồ sơ");
        }

        student.setFullName(req.fullName().trim());
        student.setDateOfBirth(req.dateOfBirth());
        student.setGender(clean(req.gender()));
        student.setPhoneNumber(clean(req.phoneNumber()));
        student.setEmail(clean(req.email()));
        student.setClassName(clean(req.className()));
        student.setFaculty(clean(req.faculty()));
        student.setAddress(clean(req.address()));
        student.setHometown(clean(req.hometown()));
        student.setEthnicity(clean(req.ethnicity()));
        student.setIdNumber(clean(req.idNumber()));
        student.setPriorityGroup(req.priorityGroup());
        if (req.status() != null) {
            student.setStatus(req.status());
        }
        student.setUpdatedAt(LocalDateTime.now(clock));

        if (student.getAccount() != null) {
            student.getAccount().setFullName(student.getFullName());
            if (student.getStatus() == StudentStatus.INACTIVE) {
                student.getAccount().setStatus(AccountStatus.LOCKED);
            }
        }

        RoomAssignment active = assignmentRepository.findByStudentIdAndStatus(id, AssignmentStatus.ACTIVE).orElse(null);
        return toResponse(student, active);
    }

    @Transactional
    public DeleteResult delete(Long id) {
        Student student = studentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy sinh viên"));
        staffScope.requireStudent(id);
        if (assignmentRepository.existsByStudentIdAndStatus(id, AssignmentStatus.ACTIVE)) {
            throw BusinessException.conflict("Sinh viên đang cư trú tại ký túc xá, vui lòng làm thủ tục trả phòng trước khi xóa");
        }

        boolean hasHistory = assignmentRepository.existsByStudentId(id)
                || registrationRepository.existsByStudentId(id)
                || contractRepository.existsByStudentId(id)
                || invoiceRepository.existsByStudentId(id)
                || maintenanceRepository.existsByStudentId(id);

        if (hasHistory) {
            student.setStatus(StudentStatus.INACTIVE);
            student.setUpdatedAt(LocalDateTime.now(clock));
            if (student.getAccount() != null) {
                student.getAccount().setStatus(AccountStatus.LOCKED);
            }
            return new DeleteResult(student.getId(), student.getStudentCode(), false, StudentStatus.INACTIVE,
                    "Sinh viên đã có lịch sử cư trú/hợp đồng/thanh toán nên được chuyển sang trạng thái ngừng hoạt động (INACTIVE)");
        }

        priorityRequests.deleteForStudent(id);
        Account linked = student.getAccount();
        student.setAccount(null);
        studentRepository.delete(student);
        studentRepository.flush();
        if (linked != null && linked.getRole() == AccountRole.STUDENT) {
            approvalRepository.deleteByRequestedById(linked.getId());
            notifications.deleteForAccount(linked.getId());
            accountRepository.delete(linked);
        }
        return new DeleteResult(id, student.getStudentCode(), true, null, "Đã xóa vĩnh viễn hồ sơ sinh viên");
    }

    private Map<Long, RoomAssignment> activeAssignmentByStudent() {
        return assignmentRepository.findAllActive().stream()
                .collect(Collectors.toMap(a -> a.getStudent().getId(), a -> a, (a, b) -> a));
    }

    private boolean matchesKeyword(Student s, String q) {
        return contains(s.getStudentCode(), q)
                || contains(s.getFullName(), q)
                || contains(s.getPhoneNumber(), q)
                || contains(s.getClassName(), q)
                || contains(s.getEmail(), q);
    }

    private boolean contains(String value, String q) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(q);
    }

    private boolean matchesExact(String value, String expectedLower) {
        return value != null && value.trim().toLowerCase(Locale.ROOT).equals(expectedLower);
    }

    private String normalizeLower(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String clean(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private StudentResponse toResponse(Student s, RoomAssignment active) {
        Room room = active == null ? null : active.getRoom();
        Account account = s.getAccount();
        return new StudentResponse(
                s.getId(), s.getStudentCode(), s.getFullName(), s.getDateOfBirth(), s.getGender(),
                s.getPhoneNumber(), s.getEmail(), s.getClassName(), s.getFaculty(), s.getAddress(),
                s.getHometown(), s.getEthnicity(), s.getIdNumber(), s.getPriorityGroup(),
                s.getPriorityGroup() == null ? null : s.getPriorityGroup().label(),
                s.getStatus(),
                account == null ? null : account.getId(),
                account == null ? null : account.getUsername(),
                active != null,
                room == null ? null : room.getId(),
                room == null ? null : room.getRoomCode(),
                room == null ? null : room.getRoomName(),
                active == null ? null : active.getStartDate(),
                s.getCreatedAt(), s.getUpdatedAt());
    }
}
