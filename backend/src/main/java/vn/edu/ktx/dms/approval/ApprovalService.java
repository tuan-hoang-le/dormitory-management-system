package vn.edu.ktx.dms.approval;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vn.edu.ktx.dms.approval.ApprovalDtos.*;
import vn.edu.ktx.dms.auth.AccountService;
import vn.edu.ktx.dms.billing.InvoiceService;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.contract.ContractDtos;
import vn.edu.ktx.dms.contract.ContractService;
import vn.edu.ktx.dms.domain.*;
import vn.edu.ktx.dms.repository.ApprovalRequestRepository;
import vn.edu.ktx.dms.repository.ContractRepository;
import vn.edu.ktx.dms.repository.InvoiceRepository;
import vn.edu.ktx.dms.repository.StudentRepository;
import vn.edu.ktx.dms.security.AccountPrincipal;
import vn.edu.ktx.dms.security.CurrentUser;
import vn.edu.ktx.dms.security.StaffScope;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Quy trình đề xuất – duyệt: nhân viên không tự thực hiện các thao tác khó đảo ngược
 * (kết thúc hợp đồng, hủy hợp đồng nháp, hủy hóa đơn) mà gửi đề xuất; quản trị viên duyệt thì
 * hệ thống gọi đúng nghiệp vụ gốc với đầy đủ kiểm tra, nên quy tắc chỉ nằm ở một chỗ.
 */
@Service
@RequiredArgsConstructor
public class ApprovalService {

    private final ApprovalRequestRepository approvalRepository;
    private final ContractRepository contractRepository;
    private final InvoiceRepository invoiceRepository;
    private final ContractService contractService;
    private final InvoiceService invoiceService;
    private final AccountService accountService;
    private final StudentRepository studentRepository;
    private final CurrentUser currentUser;
    private final vn.edu.ktx.dms.notification.NotificationService notifications;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final StaffScope staffScope;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<ApprovalResponse> list(ApprovalStatus status) {
        AccountPrincipal user = currentUser.get();
        List<ApprovalRequest> rows = user.isAdmin()
                ? approvalRepository.findAllDetailed()
                : approvalRepository.findByRequesterDetailed(user.accountId());
        return rows.stream().filter(a -> status == null || a.getStatus() == status).map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public long pendingCount() {
        return approvalRepository.countByStatus(ApprovalStatus.PENDING);
    }

    @Transactional
    public ApprovalResponse create(CreateRequest req) {
        if (approvalRepository.existsByActionTypeAndTargetIdAndStatus(req.actionType(), req.targetId(), ApprovalStatus.PENDING)) {
            throw BusinessException.conflict("Đã có đề xuất đang chờ duyệt cho đối tượng này");
        }
        ApprovalRequest a = new ApprovalRequest();
        a.setActionType(req.actionType());
        a.setTargetId(req.targetId());
        a.setReason(req.reason().trim());
        switch (req.actionType()) {
            case CONTRACT_TERMINATE, CONTRACT_CANCEL -> {
                Contract c = contractRepository.findDetailById(req.targetId())
                        .orElseThrow(() -> BusinessException.notFound("Không tìm thấy hợp đồng"));
                staffScope.requireStudent(c.getStudent().getId());
                ContractStatus expected = req.actionType() == ApprovalAction.CONTRACT_TERMINATE ? ContractStatus.ACTIVE : ContractStatus.DRAFT;
                if (c.getStatus() != expected) {
                    throw BusinessException.badRequest(req.actionType() == ApprovalAction.CONTRACT_TERMINATE
                            ? "Chỉ đề xuất kết thúc được hợp đồng đang hiệu lực"
                            : "Chỉ đề xuất hủy được hợp đồng bản nháp");
                }
                if (req.actionType() == ApprovalAction.CONTRACT_TERMINATE) {
                    if (req.terminatedDate() == null) throw BusinessException.badRequest("Vui lòng nhập ngày kết thúc thực tế");
                    // Kiểm tra công nợ ngay khi gửi đề xuất, để nhân viên biết sớm thay vì quản trị viên duyệt mới báo lỗi
                    if (!req.terminatedDate().isAfter(LocalDate.now(clock))) contractService.requireNoDebt(c.getId());
                    a.setPayload(req.terminatedDate().toString());
                }
                a.setTargetLabel(c.getContractCode() + " – " + c.getStudent().getFullName());
            }
            case INVOICE_CANCEL -> {
                Invoice i = invoiceRepository.findDetailById(req.targetId())
                        .orElseThrow(() -> BusinessException.notFound("Không tìm thấy hóa đơn"));
                staffScope.requireStudent(i.getStudent().getId());
                if (i.getStatus() == InvoiceStatus.CANCELLED) throw BusinessException.badRequest("Hóa đơn đã bị hủy trước đó");
                if (!i.getPayments().isEmpty()) throw BusinessException.badRequest("Hóa đơn đã có thanh toán, không thể hủy");
                a.setTargetLabel(i.getInvoiceCode() + " – " + i.getStudent().getFullName());
            }
            case PASSWORD_RESET -> throw BusinessException.badRequest("Sinh viên tự gửi yêu cầu đặt lại mật khẩu ở trang đăng nhập");
        }
        a.setStatus(ApprovalStatus.PENDING);
        a.setRequestedBy(currentUser.accountRef());
        a.setCreatedAt(LocalDateTime.now(clock));
        ApprovalRequest saved = approvalRepository.save(a);
        notifications.toAdmins("APPROVAL_NEW", "Đề xuất mới chờ duyệt",
                currentUser.get().fullName() + " đề xuất " + actionLabel(saved.getActionType()).toLowerCase() + ": " + saved.getTargetLabel(),
                "approvals.html?id=" + saved.getId());
        return toResponse(saved);
    }

    @Transactional
    public void requestPasswordReset(String studentCode) {
        Student found = studentRepository.findByStudentCodeIgnoreCase(studentCode).orElse(null);
        if (found == null) return;
        Student student = studentRepository.findByIdForUpdate(found.getId()).orElse(null);
        if (student == null || student.getAccount() == null) return;
        Account account = student.getAccount();
        if (account.getRole() != AccountRole.STUDENT || account.getStatus() != AccountStatus.ACTIVE) return;
        if (approvalRepository.existsByActionTypeAndTargetIdAndStatus(ApprovalAction.PASSWORD_RESET, account.getId(), ApprovalStatus.PENDING)) {
            return;
        }
        ApprovalRequest a = new ApprovalRequest();
        a.setActionType(ApprovalAction.PASSWORD_RESET);
        a.setTargetId(account.getId());
        a.setTargetLabel(shorten(student.getStudentCode() + " – " + student.getFullName(), 100));
        a.setReason("Sinh viên quên mật khẩu. Liên hệ trong hồ sơ: SĐT " + orNone(student.getPhoneNumber())
                + ", email " + orNone(student.getEmail()));
        a.setStatus(ApprovalStatus.PENDING);
        a.setRequestedBy(account);
        a.setCreatedAt(LocalDateTime.now(clock));
        ApprovalRequest saved = approvalRepository.save(a);
        notifications.toAdmins("APPROVAL_NEW", "Yêu cầu đặt lại mật khẩu",
                saved.getTargetLabel() + " quên mật khẩu, chờ bạn duyệt", "approvals.html?id=" + saved.getId());
    }

    private static String orNone(String value) {
        return StringUtils.hasText(value) ? value : "chưa có";
    }

    /** Duyệt và thực hiện ngay. Nếu nghiệp vụ gốc từ chối (ví dụ sinh viên còn nợ), toàn bộ được hoàn tác và đề xuất vẫn chờ duyệt. */
    @Transactional
    public ApprovalResponse approve(Long id, ReviewRequest req) {
        ApprovalRequest a = lockPending(id);
        switch (a.getActionType()) {
            case CONTRACT_TERMINATE -> contractService.terminate(a.getTargetId(),
                    new ContractDtos.TerminateRequest(LocalDate.parse(a.getPayload()), shorten(a.getReason(), 500)));
            // Sinh viên tự xin hủy hợp đồng nháp (không ở nữa) → trả luôn chỗ; nhân viên hủy bản nháp lập sai → giữ chỗ
            case CONTRACT_CANCEL -> contractService.cancel(a.getTargetId(), new ContractDtos.CancelRequest(shorten(a.getReason(), 500)),
                    fromStudentRequest(a.getId()));
            case INVOICE_CANCEL -> invoiceService.cancel(a.getTargetId());
            case PASSWORD_RESET -> accountService.resetStudentToDefault(a.getTargetId());
        }
        return review(a, ApprovalStatus.APPROVED, req);
    }

    @Transactional
    public ApprovalResponse reject(Long id, ReviewRequest req) {
        ApprovalRequest a = lockPending(id);
        if (req == null || !StringUtils.hasText(req.note())) throw BusinessException.badRequest("Vui lòng nhập lý do từ chối");
        return review(a, ApprovalStatus.REJECTED, req);
    }

    /** Người gửi tự rút đề xuất khi chưa được xử lý. */
    @Transactional
    public void withdraw(Long id) {
        ApprovalRequest a = lockPending(id);
        if (!a.getRequestedBy().getId().equals(currentUser.get().accountId())) {
            throw BusinessException.forbidden("Bạn chỉ được rút đề xuất do chính mình gửi");
        }
        // Yêu cầu của sinh viên đã chuyển thành đề xuất này quay lại trạng thái chờ nhân viên xử lý
        jdbc.update("UPDATE contract_requests SET status = 'PENDING', approval_id = NULL, handled_by = NULL, handled_at = NULL WHERE approval_id = ?", a.getId());
        approvalRepository.delete(a);
    }

    private ApprovalResponse review(ApprovalRequest a, ApprovalStatus status, ReviewRequest req) {
        a.setStatus(status);
        a.setReviewedBy(currentUser.accountRef());
        a.setReviewNote(req == null || !StringUtils.hasText(req.note()) ? null : req.note().trim());
        a.setReviewedAt(LocalDateTime.now(clock));
        boolean ok = status == ApprovalStatus.APPROVED;
        if (a.getActionType() == ApprovalAction.PASSWORD_RESET) {
            if (!ok) {
                notifications.toAccount(a.getRequestedBy().getId(), "PASSWORD_RESET_REJECTED", "Yêu cầu đặt lại mật khẩu bị từ chối",
                        "Lý do: " + a.getReviewNote(), "dashboard.html");
            }
            return toResponse(a);
        }
        notifications.toAccount(a.getRequestedBy().getId(), ok ? "APPROVAL_APPROVED" : "APPROVAL_REJECTED",
                (ok ? "Đề xuất đã được duyệt: " : "Đề xuất bị từ chối: ") + actionLabel(a.getActionType()).toLowerCase(),
                a.getTargetLabel() + (a.getReviewNote() == null ? "" : ". Ghi chú: " + a.getReviewNote()),
                "approvals.html?id=" + a.getId());
        syncStudentRequest(a, ok);
        return toResponse(a);
    }

    private boolean fromStudentRequest(Long approvalId) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM contract_requests WHERE approval_id = ? AND status = 'FORWARDED'",
                Long.class, approvalId);
        return n != null && n > 0;
    }

    /** Đề xuất sinh ra từ yêu cầu của sinh viên: cập nhật yêu cầu đó và báo cho sinh viên. */
    private void syncStudentRequest(ApprovalRequest a, boolean approved) {
        var rows = jdbc.queryForList("SELECT q.request_id, c.contract_id, c.contract_code, c.student_id FROM contract_requests q"
                + " JOIN contracts c ON c.contract_id = q.contract_id WHERE q.approval_id = ? AND q.status = 'FORWARDED'", a.getId());
        for (var row : rows) {
            jdbc.update("UPDATE contract_requests SET status = ?, handle_note = COALESCE(?, handle_note), handled_at = ? WHERE request_id = ?",
                    approved ? "APPROVED" : "REJECTED", a.getReviewNote(), java.sql.Timestamp.valueOf(a.getReviewedAt()), row.get("request_id"));
            String code = (String) row.get("contract_code");
            notifications.toStudent(((Number) row.get("student_id")).longValue(),
                    approved ? "CONTRACT_REQUEST_APPROVED" : "CONTRACT_REQUEST_REJECTED",
                    approved ? "Quản trị viên đã duyệt yêu cầu của bạn" : "Quản trị viên từ chối yêu cầu của bạn",
                    "Hợp đồng " + code + (approved ? " đã được xử lý theo yêu cầu" : "") + (a.getReviewNote() == null ? "" : ". Ghi chú: " + a.getReviewNote()),
                    "contracts.html?id=" + row.get("contract_id"));
        }
    }

    private ApprovalRequest lockPending(Long id) {
        ApprovalRequest a = approvalRepository.findByIdForUpdate(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy đề xuất"));
        if (a.getStatus() != ApprovalStatus.PENDING) throw BusinessException.badRequest("Đề xuất đã được xử lý");
        return a;
    }

    private static String actionLabel(ApprovalAction action) {
        return switch (action) {
            case CONTRACT_TERMINATE -> "Kết thúc hợp đồng";
            case CONTRACT_CANCEL -> "Hủy hợp đồng nháp";
            case INVOICE_CANCEL -> "Hủy hóa đơn";
            case PASSWORD_RESET -> "Đặt lại mật khẩu";
        };
    }

    private static String shorten(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    private ApprovalResponse toResponse(ApprovalRequest a) {
        return new ApprovalResponse(a.getId(), a.getActionType(), a.getTargetId(), a.getTargetLabel(),
                a.getPayload() == null ? null : LocalDate.parse(a.getPayload()), a.getReason(), a.getStatus(),
                a.getRequestedBy().getId(), a.getRequestedBy().getFullName(),
                a.getReviewedBy() == null ? null : a.getReviewedBy().getFullName(),
                a.getReviewNote(), a.getCreatedAt(), a.getReviewedAt());
    }
}
