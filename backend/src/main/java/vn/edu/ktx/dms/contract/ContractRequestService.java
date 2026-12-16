package vn.edu.ktx.dms.contract;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vn.edu.ktx.dms.approval.ApprovalDtos;
import vn.edu.ktx.dms.approval.ApprovalService;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.contract.ContractDtos.ContractResponse;
import vn.edu.ktx.dms.domain.ApprovalAction;
import vn.edu.ktx.dms.domain.ContractStatus;
import vn.edu.ktx.dms.notification.NotificationService;
import vn.edu.ktx.dms.security.AccountPrincipal;
import vn.edu.ktx.dms.security.CurrentUser;
import vn.edu.ktx.dms.security.StaffScope;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Yêu cầu của sinh viên về hợp đồng của mình, nối ba vai trò:
 * <ol>
 *     <li>Sinh viên gửi yêu cầu gia hạn (kèm ngày kết thúc mong muốn) hoặc chấm dứt / hủy hợp đồng.</li>
 *     <li>Nhân viên phụ trách tòa (hoặc quản trị viên) xử lý: gia hạn thì thực hiện ngay;
 *     chấm dứt / hủy là thao tác khó đảo ngược nên nhân viên chấp nhận sẽ tự tạo đề xuất cho quản trị viên.</li>
 *     <li>Quản trị viên duyệt đề xuất → hợp đồng kết thúc, yêu cầu của sinh viên chuyển "Đã duyệt"
 *     (cập nhật trong {@link ApprovalService}).</li>
 * </ol>
 * Mỗi bước đều gửi thông báo cho đúng người.
 */
@Service
@RequiredArgsConstructor
public class ContractRequestService {

    public enum Type { EXTEND, TERMINATE }

    public record CreateRequest(@NotNull(message = "Vui lòng chọn loại yêu cầu") Type type,
                                LocalDate requestedDate,
                                @NotBlank(message = "Vui lòng nhập lý do") @Size(max = 1000) String reason) {
    }

    public record HandleRequest(LocalDate date, @Size(max = 1000) String note) {
    }

    public record RequestResponse(Long id, Long contractId, String contractCode, String contractStatus, LocalDate contractEndDate,
                                  Long studentId, String studentCode, String studentName, String type, LocalDate requestedDate,
                                  String reason, String status, String requestedByName, String handledByName, String handleNote,
                                  Long approvalId, LocalDateTime createdAt, LocalDateTime handledAt) {
    }

    private final JdbcTemplate jdbc;
    private final ContractService contractService;
    private final ApprovalService approvalService;
    private final NotificationService notifications;
    private final CurrentUser currentUser;
    private final StaffScope staffScope;
    private final Clock clock;

    private static final String SELECT = """
            SELECT q.request_id, q.contract_id, c.contract_code, c.status, c.end_date, s.student_id, s.student_code, s.full_name,
                   q.request_type, q.requested_date, q.reason, q.status, ra.full_name, ha.full_name, q.handle_note,
                   q.approval_id, q.created_at, q.handled_at
            FROM contract_requests q
            JOIN contracts c ON c.contract_id = q.contract_id
            JOIN students s ON s.student_id = c.student_id
            JOIN accounts ra ON ra.account_id = q.requested_by
            LEFT JOIN accounts ha ON ha.account_id = q.handled_by
            """;

    @Transactional(readOnly = true)
    public List<RequestResponse> list() {
        AccountPrincipal user = currentUser.get();
        if (user.isStudent()) {
            return query(SELECT + " WHERE s.student_id = ? ORDER BY q.created_at DESC, q.request_id DESC", currentUser.requireStudentId());
        }
        List<RequestResponse> all = query(SELECT + " ORDER BY CASE WHEN q.status = 'PENDING' THEN 0 ELSE 1 END, q.created_at DESC, q.request_id DESC");
        Set<String> scope = staffScope.buildings();
        if (scope == null) return all;
        Map<Long, String> byStudent = staffScope.buildingByStudent();
        return all.stream().filter(r -> StaffScope.allowsStudent(scope, byStudent, r.studentId())).toList();
    }

    @Transactional
    public RequestResponse create(Long contractId, CreateRequest req) {
        ContractResponse c = contractService.detail(contractId).contract(); // kiểm tra hợp đồng thuộc sinh viên này
        if (req.type() == Type.EXTEND) {
            if (c.status() != ContractStatus.ACTIVE) throw BusinessException.badRequest("Chỉ xin gia hạn được hợp đồng đang hiệu lực");
            if (req.requestedDate() == null || !req.requestedDate().isAfter(c.endDate())) {
                throw BusinessException.badRequest("Ngày kết thúc mong muốn phải sau ngày kết thúc hiện tại (" + c.endDate() + ")");
            }
        } else if (c.status() != ContractStatus.ACTIVE && c.status() != ContractStatus.DRAFT) {
            throw BusinessException.badRequest("Chỉ xin chấm dứt được hợp đồng đang hiệu lực hoặc bản nháp");
        }
        jdbc.queryForList("SELECT contract_id FROM contracts WHERE contract_id = ? FOR UPDATE", Long.class, contractId);
        Long open = jdbc.queryForObject("SELECT COUNT(*) FROM contract_requests WHERE contract_id = ? AND status IN ('PENDING', 'FORWARDED')",
                Long.class, contractId);
        if (open != null && open > 0) throw BusinessException.conflict("Hợp đồng này đã có yêu cầu đang chờ xử lý");

        LocalDateTime now = LocalDateTime.now(clock);
        jdbc.update("""
                INSERT INTO contract_requests (contract_id, request_type, requested_date, reason, status, requested_by, created_at)
                VALUES (?, ?, ?, ?, 'PENDING', ?, ?)""",
                contractId, req.type().name(), req.requestedDate() == null ? null : Date.valueOf(req.requestedDate()),
                req.reason().trim(), currentUser.get().accountId(), Timestamp.valueOf(now));
        Long id = jdbc.queryForObject("SELECT MAX(request_id) FROM contract_requests WHERE contract_id = ?", Long.class, contractId);

        String what = req.type() == Type.EXTEND
                ? "xin gia hạn hợp đồng " + c.contractCode() + " đến " + req.requestedDate()
                : (c.status() == ContractStatus.DRAFT ? "xin hủy hợp đồng " : "xin chấm dứt hợp đồng ") + c.contractCode();
        notifications.toBuildingTeam(staffScope.buildingByStudent().get(c.studentId()), "CONTRACT_REQUEST_NEW",
                "Yêu cầu hợp đồng từ sinh viên", c.studentName() + " " + what + ". Lý do: " + req.reason().trim(),
                "contracts.html?request=" + id);
        return get(id);
    }

    /** Nhân viên / quản trị viên chấp nhận yêu cầu. */
    @Transactional
    public RequestResponse approve(Long id, HandleRequest req) {
        RequestResponse r = lockPending(id);
        AccountPrincipal user = currentUser.get();
        String note = req == null || !StringUtils.hasText(req.note()) ? null : req.note().trim();
        LocalDate date = req == null ? null : req.date();
        if (Type.valueOf(r.type()) == Type.EXTEND) {
            LocalDate newEnd = date != null ? date : r.requestedDate();
            contractService.extend(r.contractId(), new ContractDtos.ExtendRequest(newEnd, shorten("Theo yêu cầu của sinh viên" + (note == null ? "" : ": " + note), 500)));
            finish(id, "APPROVED", note, null);
            notifyStudent(r, "CONTRACT_REQUEST_APPROVED", "Yêu cầu gia hạn đã được chấp nhận",
                    "Hợp đồng " + r.contractCode() + " gia hạn đến " + newEnd);
            return get(id);
        }
        boolean draft = ContractStatus.DRAFT.name().equals(r.contractStatus());
        LocalDate today = LocalDate.now(clock);
        LocalDate endDate = date != null ? date
                : r.requestedDate() != null && r.requestedDate().isAfter(today) ? r.requestedDate() : today;
        String reason = shorten("Sinh viên yêu cầu: " + r.reason() + (note == null ? "" : ". " + note), 500);
        if (user.isAdmin()) {
            if (draft) contractService.cancel(r.contractId(), new ContractDtos.CancelRequest(reason));
            else contractService.terminate(r.contractId(), new ContractDtos.TerminateRequest(endDate, reason));
            finish(id, "APPROVED", note, null);
            notifyStudent(r, "CONTRACT_REQUEST_APPROVED", draft ? "Yêu cầu hủy hợp đồng đã được chấp nhận" : "Yêu cầu chấm dứt hợp đồng đã được chấp nhận",
                    "Hợp đồng " + r.contractCode() + (draft ? " đã được hủy" : " kết thúc ngày " + endDate));
            return get(id);
        }
        // Nhân viên: chuyển thành đề xuất cho quản trị viên duyệt
        var approval = approvalService.create(new ApprovalDtos.CreateRequest(
                draft ? ApprovalAction.CONTRACT_CANCEL : ApprovalAction.CONTRACT_TERMINATE, r.contractId(), reason, draft ? null : endDate));
        finish(id, "FORWARDED", note, approval.id());
        notifyStudent(r, "CONTRACT_REQUEST_FORWARDED", "Yêu cầu đã được chuyển quản trị viên duyệt",
                "Nhân viên đã xác nhận yêu cầu " + (draft ? "hủy" : "chấm dứt") + " hợp đồng " + r.contractCode() + ", đang chờ quản trị viên duyệt");
        return get(id);
    }

    @Transactional
    public RequestResponse reject(Long id, HandleRequest req) {
        RequestResponse r = lockPending(id);
        if (req == null || !StringUtils.hasText(req.note())) throw BusinessException.badRequest("Vui lòng nhập lý do từ chối");
        finish(id, "REJECTED", req.note().trim(), null);
        notifyStudent(r, "CONTRACT_REQUEST_REJECTED", "Yêu cầu về hợp đồng bị từ chối", "Lý do: " + req.note().trim());
        return get(id);
    }

    /** Sinh viên rút yêu cầu khi chưa được xử lý. */
    @Transactional
    public void withdraw(Long id) {
        jdbc.queryForList("SELECT request_id FROM contract_requests WHERE request_id = ? FOR UPDATE", Long.class, id);
        RequestResponse r = get(id);
        if (!r.studentId().equals(currentUser.requireStudentId())) throw BusinessException.forbidden("Bạn chỉ được rút yêu cầu của chính mình");
        if (!"PENDING".equals(r.status())) throw BusinessException.badRequest("Yêu cầu đã được xử lý, không thể rút");
        jdbc.update("UPDATE contract_requests SET status = 'WITHDRAWN', handled_at = ? WHERE request_id = ?",
                Timestamp.valueOf(LocalDateTime.now(clock)), id);
    }

    private RequestResponse lockPending(Long id) {
        jdbc.queryForList("SELECT request_id FROM contract_requests WHERE request_id = ? FOR UPDATE", Long.class, id);
        RequestResponse r = get(id);
        staffScope.requireStudent(r.studentId());
        if (!"PENDING".equals(r.status())) throw BusinessException.badRequest("Yêu cầu đã được xử lý");
        return r;
    }

    private void finish(Long id, String status, String note, Long approvalId) {
        jdbc.update("UPDATE contract_requests SET status = ?, handled_by = ?, handle_note = ?, approval_id = ?, handled_at = ? WHERE request_id = ?",
                status, currentUser.get().accountId(), note, approvalId, Timestamp.valueOf(LocalDateTime.now(clock)), id);
    }

    private void notifyStudent(RequestResponse r, String type, String title, String message) {
        notifications.toStudent(r.studentId(), type, title, message, "contracts.html?id=" + r.contractId());
    }

    private RequestResponse get(Long id) {
        List<RequestResponse> rows = query(SELECT + " WHERE q.request_id = ?", id);
        if (rows.isEmpty()) throw BusinessException.notFound("Không tìm thấy yêu cầu");
        return rows.get(0);
    }

    private List<RequestResponse> query(String sql, Object... args) {
        return jdbc.query(sql, (rs, i) -> new RequestResponse(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                rs.getDate(5) == null ? null : rs.getDate(5).toLocalDate(), rs.getLong(6), rs.getString(7), rs.getString(8),
                rs.getString(9), rs.getDate(10) == null ? null : rs.getDate(10).toLocalDate(), rs.getString(11), rs.getString(12),
                rs.getString(13), rs.getString(14), rs.getString(15), rs.getObject(16) == null ? null : rs.getLong(16),
                rs.getTimestamp(17).toLocalDateTime(), rs.getTimestamp(18) == null ? null : rs.getTimestamp(18).toLocalDateTime()), args);
    }

    private static String shorten(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
