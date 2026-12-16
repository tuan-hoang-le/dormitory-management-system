package vn.edu.ktx.dms.approval;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.ktx.dms.billing.InvoiceService;
import vn.edu.ktx.dms.contract.ContractRequestService;
import vn.edu.ktx.dms.domain.RegistrationStatus;
import vn.edu.ktx.dms.domain.RequestStatus;
import vn.edu.ktx.dms.maintenance.MaintenanceService;
import vn.edu.ktx.dms.priority.PriorityRequestService;
import vn.edu.ktx.dms.registration.RegistrationService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StudentInboxService {

    public enum Category { CONTRACT, REGISTRATION, PAYMENT, MAINTENANCE, PRIORITY }

    public record InboxItem(Category category, Long id, String title, String studentCode, String studentName,
                            String detail, BigDecimal amount, LocalDateTime createdAt, String link) {
    }

    private final ContractRequestService contractRequestService;
    private final RegistrationService registrationService;
    private final InvoiceService invoiceService;
    private final MaintenanceService maintenanceService;
    private final PriorityRequestService priorityRequestService;

    @Transactional(readOnly = true)
    public List<InboxItem> pending() {
        List<InboxItem> items = new ArrayList<>();
        contractRequestService.list().stream().filter(r -> "PENDING".equals(r.status())).forEach(r -> items.add(new InboxItem(
                Category.CONTRACT, r.id(), contractTitle(r), r.studentCode(), r.studentName(),
                r.contractCode() + ". Lý do: " + r.reason(), null, r.createdAt(), "contracts.html?request=" + r.id())));
        registrationService.listPendingInScope().forEach(r -> items.add(new InboxItem(
                Category.REGISTRATION, r.id(), "Đăng ký ở", r.studentCode(), r.studentName(),
                r.preferredRoomCode() == null ? "Chưa chọn phòng" : "Phòng mong muốn: " + r.preferredRoomCode(),
                null, r.registeredAt(), "registrations.html?id=" + r.id())));
        invoiceService.listClaimedTransfers().forEach(i -> items.add(new InboxItem(
                Category.PAYMENT, i.id(), "Báo đã chuyển khoản", i.studentCode(), i.studentName(),
                "Hóa đơn " + i.invoiceCode() + " kỳ " + i.billingPeriod(), i.remainingAmount(), i.transferClaimedAt(),
                "payments.html?id=" + i.id())));
        maintenanceService.list(RequestStatus.PENDING, null, null, null, null, false).forEach(m -> items.add(new InboxItem(
                Category.MAINTENANCE, m.id(), "Báo sự cố", m.studentCode(), m.studentName(),
                "Phòng " + m.roomCode() + ": " + m.title(), null, m.createdAt(), "requests.html?id=" + m.id())));
        priorityRequestService.list(PriorityRequestService.Status.PENDING, null).forEach(p -> items.add(new InboxItem(
                Category.PRIORITY, p.id(), "Xác nhận diện ưu tiên", p.studentCode(), p.studentName(),
                p.priorityLabel(), null, p.createdAt(), "approvals.html?priority=" + p.id())));
        items.sort(Comparator.comparing(InboxItem::createdAt));
        return items;
    }

    private static String contractTitle(ContractRequestService.RequestResponse r) {
        if ("EXTEND".equals(r.type())) return "Xin gia hạn hợp đồng";
        return "DRAFT".equals(r.contractStatus()) ? "Xin hủy hợp đồng" : "Xin chấm dứt hợp đồng";
    }
}
