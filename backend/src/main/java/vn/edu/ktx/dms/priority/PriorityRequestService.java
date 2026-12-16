package vn.edu.ktx.dms.priority;

import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.domain.PriorityGroup;
import vn.edu.ktx.dms.domain.Student;
import vn.edu.ktx.dms.notification.NotificationService;
import vn.edu.ktx.dms.repository.StudentRepository;
import vn.edu.ktx.dms.security.AccountPrincipal;
import vn.edu.ktx.dms.security.CurrentUser;
import vn.edu.ktx.dms.security.StaffScope;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PriorityRequestService {

    public enum Status { PENDING, APPROVED, REJECTED }

    public record HandleRequest(@Size(max = 500, message = "Ghi chú tối đa 500 ký tự") String note) {
    }

    public record PriorityRequestResponse(Long id, Long studentId, String studentCode, String studentName,
                                          PriorityGroup priorityGroup, String priorityLabel, int discountPercent,
                                          String currentPriorityLabel, String note, String fileName, String contentType,
                                          long fileSize, Status status, String handledByName, String handleNote,
                                          LocalDateTime createdAt, LocalDateTime handledAt) {
    }

    public record ProofFile(Resource resource, String fileName, String contentType) {
    }

    private static final String SELECT = """
            SELECT q.request_id, s.student_id, s.student_code, s.full_name, q.priority_group, s.priority_group,
                   q.note, q.file_name, q.content_type, q.file_size, q.status, h.full_name, q.handle_note,
                   q.created_at, q.handled_at
            FROM priority_requests q
            JOIN students s ON s.student_id = q.student_id
            LEFT JOIN accounts h ON h.account_id = q.handled_by
            WHERE 1 = 1""";

    private final JdbcTemplate jdbc;
    private final StudentRepository studentRepository;
    private final PriorityDiscountService discounts;
    private final ProofStorage storage;
    private final NotificationService notifications;
    private final CurrentUser currentUser;
    private final StaffScope staffScope;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<PriorityRequestResponse> list(Status status, Long studentId) {
        Long target = currentUser.get().isStudent() ? currentUser.requireStudentId() : studentId;
        StringBuilder sql = new StringBuilder(SELECT);
        List<Object> args = new ArrayList<>();
        if (target != null) {
            sql.append(" AND q.student_id = ?");
            args.add(target);
        }
        if (status != null) {
            sql.append(" AND q.status = ?");
            args.add(status.name());
        }
        sql.append(" ORDER BY q.created_at DESC, q.request_id DESC");
        Set<String> scope = staffScope.buildings();
        Map<Long, String> buildingByStudent = scope == null ? Map.of() : staffScope.buildingByStudent();
        return query(sql.toString(), args.toArray()).stream()
                .filter(r -> StaffScope.allowsStudent(scope, buildingByStudent, r.studentId()))
                .toList();
    }

    @Transactional
    public PriorityRequestResponse create(PriorityGroup group, String note, MultipartFile file) {
        Student student = studentRepository.findByIdForUpdate(currentUser.requireStudentId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy hồ sơ sinh viên"));
        if (group == null) throw BusinessException.badRequest("Vui lòng chọn diện ưu tiên");
        String cleanNote = StringUtils.hasText(note) ? note.trim() : null;
        if (cleanNote != null && cleanNote.length() > 500) throw BusinessException.badRequest("Ghi chú tối đa 500 ký tự");
        List<PriorityRequestResponse> previous = query(SELECT + " AND q.student_id = ?", student.getId());
        if (previous.stream().anyMatch(r -> r.status() == Status.PENDING)) {
            throw BusinessException.conflict("Bạn đã có minh chứng đang chờ nhân viên kiểm tra");
        }
        if (group == student.getPriorityGroup()
                && previous.stream().anyMatch(r -> r.status() == Status.APPROVED && r.priorityGroup() == group)) {
            throw BusinessException.conflict("Diện ưu tiên này của bạn đã được xác nhận");
        }
        ProofStorage.StoredProof proof = storage.save(file);
        jdbc.update("""
                INSERT INTO priority_requests (student_id, priority_group, note, file_name, stored_name, content_type, file_size, status, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, 'PENDING', ?)""",
                student.getId(), group.name(), cleanNote, proof.fileName(), proof.storedName(), proof.contentType(), proof.size(),
                Timestamp.valueOf(LocalDateTime.now(clock)));
        Long id = jdbc.queryForObject("SELECT request_id FROM priority_requests WHERE stored_name = ?", Long.class, proof.storedName());
        notifications.toBuildingTeam(staffScope.buildingByStudent().get(student.getId()), "PRIORITY_REQUEST_NEW",
                "Minh chứng diện ưu tiên cần kiểm tra",
                student.getFullName() + " (" + student.getStudentCode() + "): " + group.label(), "approvals.html?priority=" + id);
        return get(id);
    }

    @Transactional
    public PriorityRequestResponse approve(Long id, HandleRequest req) {
        PriorityRequestResponse r = lockPending(id);
        Student student = studentRepository.findByIdForUpdate(r.studentId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy sinh viên"));
        student.setPriorityGroup(r.priorityGroup());
        student.setUpdatedAt(LocalDateTime.now(clock));
        studentRepository.flush();
        finish(id, Status.APPROVED, req);
        int percent = r.discountPercent();
        notifications.toStudent(r.studentId(), "PRIORITY_REQUEST_APPROVED", "Diện ưu tiên đã được xác nhận",
                r.priorityLabel() + (percent > 0 ? ". Giảm " + percent + "% tiền phòng từ hóa đơn lập sau thời điểm này" : ""), "profile.html");
        return get(id);
    }

    @Transactional
    public PriorityRequestResponse reject(Long id, HandleRequest req) {
        PriorityRequestResponse r = lockPending(id);
        if (req == null || !StringUtils.hasText(req.note())) throw BusinessException.badRequest("Vui lòng nhập lý do từ chối");
        finish(id, Status.REJECTED, req);
        notifications.toStudent(r.studentId(), "PRIORITY_REQUEST_REJECTED", "Minh chứng diện ưu tiên chưa được chấp nhận",
                "Lý do: " + req.note().trim() + ". Bạn có thể gửi lại minh chứng khác", "profile.html");
        return get(id);
    }

    @Transactional
    public void withdraw(Long id) {
        lock(id);
        PriorityRequestResponse r = get(id);
        if (!r.studentId().equals(currentUser.requireStudentId())) throw BusinessException.forbidden("Bạn chỉ được rút yêu cầu của chính mình");
        if (r.status() != Status.PENDING) throw BusinessException.badRequest("Yêu cầu đã được xử lý, không thể rút");
        storage.deleteAfterCommit(storedName(id));
        jdbc.update("DELETE FROM priority_requests WHERE request_id = ?", id);
    }

    @Transactional(readOnly = true)
    public ProofFile proof(Long id) {
        PriorityRequestResponse r = get(id);
        AccountPrincipal user = currentUser.get();
        if (user.isStudent() && !r.studentId().equals(user.studentId())) {
            throw BusinessException.forbidden("Bạn chỉ được xem minh chứng của chính mình");
        }
        staffScope.requireStudent(r.studentId());
        return new ProofFile(storage.load(storedName(id)), r.fileName(), r.contentType());
    }

    @Transactional
    public void deleteForStudent(Long studentId) {
        jdbc.queryForList("SELECT stored_name FROM priority_requests WHERE student_id = ?", String.class, studentId)
                .forEach(storage::deleteAfterCommit);
        jdbc.update("DELETE FROM priority_requests WHERE student_id = ?", studentId);
    }

    @Transactional(readOnly = true)
    public boolean handledBy(Long accountId) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM priority_requests WHERE handled_by = ?", Long.class, accountId);
        return n != null && n > 0;
    }

    private void lock(Long id) {
        jdbc.queryForList("SELECT request_id FROM priority_requests WHERE request_id = ? FOR UPDATE", Long.class, id);
    }

    private PriorityRequestResponse lockPending(Long id) {
        lock(id);
        PriorityRequestResponse r = get(id);
        staffScope.requireStudent(r.studentId());
        if (r.status() != Status.PENDING) throw BusinessException.badRequest("Yêu cầu đã được xử lý");
        return r;
    }

    private void finish(Long id, Status status, HandleRequest req) {
        String note = req == null || !StringUtils.hasText(req.note()) ? null : req.note().trim();
        jdbc.update("UPDATE priority_requests SET status = ?, handled_by = ?, handle_note = ?, handled_at = ? WHERE request_id = ?",
                status.name(), currentUser.get().accountId(), note, Timestamp.valueOf(LocalDateTime.now(clock)), id);
    }

    private String storedName(Long id) {
        return jdbc.queryForObject("SELECT stored_name FROM priority_requests WHERE request_id = ?", String.class, id);
    }

    private PriorityRequestResponse get(Long id) {
        return query(SELECT + " AND q.request_id = ?", id).stream().findFirst()
                .orElseThrow(() -> BusinessException.notFound("Yêu cầu không tồn tại hoặc sinh viên đã rút"));
    }

    private List<PriorityRequestResponse> query(String sql, Object... args) {
        Map<PriorityGroup, Integer> percents = discounts.percents();
        return jdbc.query(sql, (rs, i) -> {
            PriorityGroup group = PriorityGroup.valueOf(rs.getString(5));
            String current = rs.getString(6);
            Timestamp handledAt = rs.getTimestamp(15);
            return new PriorityRequestResponse(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                    group, group.label(), percents.getOrDefault(group, 0),
                    current == null ? null : PriorityGroup.valueOf(current).label(),
                    rs.getString(7), rs.getString(8), rs.getString(9), rs.getLong(10), Status.valueOf(rs.getString(11)),
                    rs.getString(12), rs.getString(13), rs.getTimestamp(14).toLocalDateTime(),
                    handledAt == null ? null : handledAt.toLocalDateTime());
        }, args);
    }
}
