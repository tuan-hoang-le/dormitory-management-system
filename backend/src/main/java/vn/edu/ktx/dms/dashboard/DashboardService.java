package vn.edu.ktx.dms.dashboard;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.ktx.dms.approval.ApprovalService;
import vn.edu.ktx.dms.billing.BillingDtos.InvoiceResponse;
import vn.edu.ktx.dms.billing.InvoiceService;
import vn.edu.ktx.dms.contract.ContractDtos.ContractResponse;
import vn.edu.ktx.dms.contract.ContractService;
import vn.edu.ktx.dms.domain.*;
import vn.edu.ktx.dms.maintenance.MaintenanceDtos.RequestResponse;
import vn.edu.ktx.dms.maintenance.MaintenanceService;
import vn.edu.ktx.dms.registration.RegistrationService;
import vn.edu.ktx.dms.report.ReportDtos.RoomReport;
import vn.edu.ktx.dms.report.ReportService;
import vn.edu.ktx.dms.repository.RoomAssignmentRepository;
import vn.edu.ktx.dms.security.AccountPrincipal;
import vn.edu.ktx.dms.security.CurrentUser;
import vn.edu.ktx.dms.security.StaffScope;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Trang tổng quan theo vai trò. Chỉ ghép dữ liệu từ các service nghiệp vụ, nên tự động tuân theo
 * đúng quy tắc phân quyền, phân khu và "sinh viên chỉ thấy dữ liệu của mình" của từng service.
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final ContractService contractService;
    private final InvoiceService invoiceService;
    private final MaintenanceService maintenanceService;
    private final RegistrationService registrationService;
    private final ReportService reportService;
    private final ApprovalService approvalService;
    private final RoomAssignmentRepository assignmentRepository;
    private final CurrentUser currentUser;
    private final StaffScope staffScope;

    public record StudentDashboard(String roomCode, String building, LocalDate residentSince,
                                   ContractResponse currentContract, long unpaidInvoices, BigDecimal amountDue,
                                   long overdueInvoices, long openRequests, String latestRegistrationStatus,
                                   List<InvoiceResponse> invoicesToPay, List<RequestResponse> recentRequests) {
    }

    public record StaffDashboard(String role, Set<String> buildings, RoomReport rooms, long pendingRegistrations,
                                 long pendingRequests, long inProgressRequests, long myAssignedRequests,
                                 long overdueInvoices, BigDecimal overdueAmount, List<ContractResponse> expiringContracts,
                                 long pendingApprovals, List<RequestResponse> urgentRequests) {
    }

    /**
     * Số liệu tổng quan của nhân viên/quản trị viên là thống kê toàn khu, được lưu đệm 15 giây theo
     * (vai trò, khu phụ trách) để hàng trăm người mở cùng lúc không phải tính lại từ đầu.
     * Phần riêng của từng người (việc được giao, đề xuất của mình) luôn tính mới.
     */
    private static final long SHARED_TTL_MS = 15_000;
    private record SharedStats(RoomReport rooms, long pendingRegistrations, long pendingRequests,
                               List<RequestResponse> inProgress, long overdueInvoices, BigDecimal overdueAmount,
                               List<ContractResponse> expiringContracts, List<RequestResponse> urgentRequests, long createdAt) {
    }
    private final java.util.concurrent.ConcurrentHashMap<String, SharedStats> sharedCache = new java.util.concurrent.ConcurrentHashMap<>();

    @Transactional(readOnly = true)
    public Object dashboard() {
        AccountPrincipal user = currentUser.get();
        return user.isStudent() ? student(user) : staff(user);
    }

    /** Xóa bộ đệm (dùng trong kiểm thử hoặc khi cần số liệu tức thời). */
    public void evictCache() {
        sharedCache.clear();
    }

    private StudentDashboard student(AccountPrincipal user) {
        Long studentId = currentUser.requireStudentId();
        var residence = assignmentRepository.findByStudentIdAndStatus(studentId, AssignmentStatus.ACTIVE);
        List<ContractResponse> contracts = contractService.list(null, null, false);
        ContractResponse current = contracts.stream()
                .filter(c -> c.status() == ContractStatus.ACTIVE || c.status() == ContractStatus.DRAFT)
                .findFirst().orElse(null);
        List<InvoiceResponse> open = invoiceService.list(null, null, null, false).stream()
                .filter(i -> i.status() != InvoiceStatus.CANCELLED && i.remainingAmount().signum() > 0)
                .sorted(Comparator.comparing(InvoiceResponse::dueDate))
                .toList();
        List<RequestResponse> requests = maintenanceService.list(null, null, null, null, null, false);
        long openRequests = requests.stream()
                .filter(r -> r.status() == RequestStatus.PENDING || r.status() == RequestStatus.IN_PROGRESS).count();
        String latestRegistration = registrationService.list(null, null).stream()
                .findFirst().map(r -> r.status().name()).orElse(null);
        return new StudentDashboard(
                residence.map(a -> a.getRoom().getRoomCode()).orElse(null),
                residence.map(a -> a.getRoom().getBuilding()).orElse(null),
                residence.map(RoomAssignment::getStartDate).orElse(null),
                current, open.size(),
                open.stream().map(InvoiceResponse::remainingAmount).reduce(BigDecimal.ZERO, BigDecimal::add),
                open.stream().filter(InvoiceResponse::overdue).count(),
                openRequests, latestRegistration,
                open.stream().limit(3).toList(),
                requests.stream().limit(3).toList());
    }

    private StaffDashboard staff(AccountPrincipal user) {
        Set<String> buildings = staffScope.buildings();
        String key = user.role() + "|" + (buildings == null ? "*" : String.join(",", buildings));
        long now = System.currentTimeMillis();
        SharedStats shared = sharedCache.compute(key, (k, old) ->
                old != null && now - old.createdAt() < SHARED_TTL_MS ? old : computeShared(now));
        long approvals = user.isAdmin()
                ? approvalService.pendingCount()
                : approvalService.list(ApprovalStatus.PENDING).size();
        return new StaffDashboard(user.role().name(), buildings, shared.rooms(), shared.pendingRegistrations(),
                shared.pendingRequests(), shared.inProgress().size(),
                shared.inProgress().stream().filter(r -> user.accountId().equals(r.assignedToId())).count(),
                shared.overdueInvoices(), shared.overdueAmount(), shared.expiringContracts(), approvals, shared.urgentRequests());
    }

    private SharedStats computeShared(long now) {
        List<RequestResponse> pending = maintenanceService.list(RequestStatus.PENDING, null, null, null, null, false);
        List<RequestResponse> inProgress = maintenanceService.list(RequestStatus.IN_PROGRESS, null, null, null, null, false);
        List<InvoiceResponse> overdue = invoiceService.list(null, null, null, true);
        return new SharedStats(reportService.rooms(null, null, null),
                registrationService.list(RegistrationStatus.PENDING, null).size(),
                pending.size(), inProgress, overdue.size(),
                overdue.stream().map(InvoiceResponse::remainingAmount).reduce(BigDecimal.ZERO, BigDecimal::add),
                contractService.list(null, null, true),
                java.util.stream.Stream.concat(pending.stream(), inProgress.stream())
                        .filter(r -> r.priority() == RequestPriority.HIGH).limit(5).toList(), now);
    }
}
