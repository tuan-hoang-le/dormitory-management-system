package vn.edu.ktx.dms.contract;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.contract.ContractDtos.*;
import vn.edu.ktx.dms.domain.*;
import vn.edu.ktx.dms.repository.*;
import vn.edu.ktx.dms.room.RoomOccupancyService;
import vn.edu.ktx.dms.security.AccountPrincipal;
import vn.edu.ktx.dms.security.CurrentUser;
import vn.edu.ktx.dms.security.StaffScope;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ContractService {

    private static final List<ContractStatus> BLOCKING_STATUSES = List.of(ContractStatus.DRAFT, ContractStatus.ACTIVE,
            ContractStatus.EXPIRED, ContractStatus.TERMINATED);
    private static final List<ContractStatus> OPEN_STATUSES = List.of(ContractStatus.DRAFT, ContractStatus.ACTIVE);

    private final ContractRepository contractRepository;
    private final ContractHistoryRepository historyRepository;
    private final StudentRepository studentRepository;
    private final RoomAssignmentRepository assignmentRepository;
    private final InvoiceRepository invoiceRepository;
    private final RoomOccupancyService occupancyService;
    private final CurrentUser currentUser;
    private final vn.edu.ktx.dms.config.RoomTypePriceService priceService;
    private final vn.edu.ktx.dms.notification.NotificationService notifications;
    private final StaffScope staffScope;
    private final Clock clock;

    @Value("${app.contract-expiring-days}")
    private int expiringDays;

    @Transactional(readOnly = true)
    public List<ContractResponse> list(ContractStatus status, String keyword, boolean expiringOnly) {
        AccountPrincipal user = currentUser.get();
        List<Contract> contracts = user.isStudent()
                ? contractRepository.findByStudentIdWithStudent(currentUser.requireStudentId())
                : contractRepository.findAllWithStudent();
        Map<Long, String> roomByStudent = currentRoomCodes();
        Set<Long> withOpenContract = new HashSet<>(contractRepository.findStudentIdsWithStatus(OPEN_STATUSES));
        String q = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        Set<String> scope = staffScope.buildings();
        Map<Long, String> buildingByStudent = scope == null ? Map.of() : staffScope.buildingByStudent();
        return contracts.stream()
                .filter(c -> StaffScope.allowsStudent(scope, buildingByStudent, c.getStudent().getId()))
                .filter(c -> status == null || c.getStatus() == status)
                .filter(c -> q.isEmpty()
                        || c.getContractCode().toLowerCase(Locale.ROOT).contains(q)
                        || c.getStudent().getStudentCode().toLowerCase(Locale.ROOT).contains(q)
                        || c.getStudent().getFullName().toLowerCase(Locale.ROOT).contains(q))
                .map(c -> toResponse(c, roomByStudent.get(c.getStudent().getId()), withOpenContract))
                .filter(r -> !expiringOnly || r.expiringSoon())
                .toList();
    }

    @Transactional(readOnly = true)
    public ContractDetail detail(Long id) {
        Contract contract = loadVisible(id);
        List<HistoryResponse> history = historyRepository.findByContractId(id).stream()
                .map(h -> new HistoryResponse(h.getId(), h.getAction(), h.getOldValue(), h.getNewValue(), h.getNote(),
                        h.getChangedBy() == null ? "Hệ thống" : h.getChangedBy().getFullName(), h.getCreatedAt()))
                .toList();
        Set<Long> withOpenContract = new HashSet<>(contractRepository.findStudentIdsWithStatus(OPEN_STATUSES));
        return new ContractDetail(toResponse(contract, currentRoomCode(contract.getStudent().getId()), withOpenContract), history);
    }

    @Transactional
    public ContractResponse create(CreateRequest req) {
        Student student = studentRepository.findByIdForUpdate(req.studentId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy sinh viên"));
        if (student.getStatus() != StudentStatus.ACTIVE) {
            throw BusinessException.badRequest("Hồ sơ sinh viên đã ngừng hoạt động");
        }
        RoomAssignment assignment = assignmentRepository.findByStudentIdAndStatus(student.getId(), AssignmentStatus.ACTIVE)
                .orElseThrow(() -> BusinessException.badRequest("Sinh viên chưa được phân phòng, cần phân phòng trước khi lập hợp đồng"));
        staffScope.require(assignment.getRoom());
        if (!assignment.getRoom().acceptsResidents()) {
            throw BusinessException.badRequest("Phòng " + assignment.getRoom().getRoomCode() + " đang bảo trì hoặc ngừng sử dụng");
        }
        validateDates(req.startDate(), req.endDate());
        ensureNoOverlap(student.getId(), req.startDate(), req.endDate(), null);
        String code = StringUtils.hasText(req.contractCode()) ? req.contractCode().trim() : nextContractCode(req.startDate());
        if (contractRepository.existsByContractCode(code)) {
            throw BusinessException.conflict("Mã hợp đồng " + code + " đã tồn tại");
        }

        Contract contract = new Contract();
        contract.setContractCode(code);
        contract.setStudent(student);
        contract.setStartDate(req.startDate());
        contract.setEndDate(req.endDate());
        BigDecimal fee = req.monthlyFee() != null ? req.monthlyFee() : priceService.priceOf(assignment.getRoom().getRoomType());
        if (fee == null) {
            throw BusinessException.badRequest("Loại phòng \"" + assignment.getRoom().getRoomType()
                    + "\" chưa có giá thuê, vui lòng nhập tiền phòng hoặc nhờ quản trị viên cấu hình bảng giá");
        }
        contract.setMonthlyFee(fee);
        contract.setStatus(ContractStatus.DRAFT);
        contract.setCreatedBy(currentUser.accountRef());
        contractRepository.save(contract);

        if (assignment.getContract() == null) assignment.setContract(contract);
        record(contract, ContractAction.CREATE, null, describe(contract), "Tạo hợp đồng bản nháp");
        notifyStudent(contract, "CONTRACT_NEW", "Hợp đồng mới đã được lập",
                "Hợp đồng " + code + " từ " + req.startDate() + " đến " + req.endDate() + ", chờ hai bên ký");
        return toResponse(contract, assignment.getRoom().getRoomCode());
    }

    @Transactional
    public ContractResponse update(Long id, UpdateRequest req) {
        Contract contract = loadForUpdate(id);
        String before = describe(contract);
        if (contract.getStatus() == ContractStatus.DRAFT) {
            LocalDate start = req.startDate() != null ? req.startDate() : contract.getStartDate();
            LocalDate end = req.endDate() != null ? req.endDate() : contract.getEndDate();
            validateDates(start, end);
            ensureNoOverlap(contract.getStudent().getId(), start, end, contract.getId());
            if (StringUtils.hasText(req.contractCode()) && !req.contractCode().trim().equals(contract.getContractCode())) {
                String code = req.contractCode().trim();
                if (contractRepository.existsByContractCodeAndIdNot(code, contract.getId())) {
                    throw BusinessException.conflict("Mã hợp đồng " + code + " đã tồn tại");
                }
                contract.setContractCode(code);
            }
            contract.setStartDate(start);
            contract.setEndDate(end);
            if (req.monthlyFee() != null) contract.setMonthlyFee(req.monthlyFee());
        } else if (contract.getStatus() == ContractStatus.ACTIVE) {
            if (!currentUser.get().isAdmin()) {
                throw BusinessException.forbidden("Chỉ quản trị viên mới được điều chỉnh tiền phòng của hợp đồng đang hiệu lực");
            }
            boolean changesLockedFields = (req.startDate() != null && !req.startDate().equals(contract.getStartDate()))
                    || (req.endDate() != null && !req.endDate().equals(contract.getEndDate()))
                    || (StringUtils.hasText(req.contractCode()) && !req.contractCode().trim().equals(contract.getContractCode()));
            if (changesLockedFields) {
                throw BusinessException.badRequest("Hợp đồng đang hiệu lực chỉ được điều chỉnh tiền phòng; muốn đổi thời hạn hãy dùng chức năng gia hạn hoặc kết thúc");
            }
            if (req.monthlyFee() == null) throw BusinessException.badRequest("Không có thông tin nào thay đổi");
            contract.setMonthlyFee(req.monthlyFee());
        } else {
            throw BusinessException.badRequest("Không thể chỉnh sửa hợp đồng ở trạng thái " + contract.getStatus());
        }
        String after = describe(contract);
        if (!before.equals(after)) record(contract, ContractAction.UPDATE, before, after, req.note());
        return toResponse(contract, currentRoomCode(contract.getStudent().getId()));
    }

    @Transactional
    public ContractResponse sign(Long id) {
        Contract contract = loadForUpdate(id);
        if (contract.getStatus() != ContractStatus.DRAFT || contract.getSignedAt() != null) {
            throw BusinessException.badRequest("Chỉ hợp đồng bản nháp chưa ký mới được xác nhận ký");
        }
        RoomAssignment assignment = assignmentRepository.findByStudentIdAndStatus(contract.getStudent().getId(), AssignmentStatus.ACTIVE)
                .orElseThrow(() -> BusinessException.badRequest("Sinh viên không còn phân phòng hiệu lực, không thể ký hợp đồng"));
        LocalDate today = LocalDate.now(clock);
        if (contract.getEndDate().isBefore(today)) {
            throw BusinessException.badRequest("Hợp đồng đã quá ngày kết thúc, không thể ký");
        }
        contract.setSignedAt(LocalDateTime.now(clock));
        record(contract, ContractAction.SIGN, null, null, "Hai bên xác nhận ký kết");
        notifyStudent(contract, "CONTRACT_SIGNED", "Hợp đồng đã được ký", "Hợp đồng " + contract.getContractCode() + " đã được xác nhận ký");
        if (!contract.getStartDate().isAfter(today)) {
            contract.setStatus(ContractStatus.ACTIVE);
            record(contract, ContractAction.ACTIVATE, ContractStatus.DRAFT.name(), ContractStatus.ACTIVE.name(), "Hợp đồng có hiệu lực");
        }
        return toResponse(contract, assignment.getRoom().getRoomCode());
    }

    @Transactional
    public ContractResponse extend(Long id, ExtendRequest req) {
        Contract contract = loadForUpdate(id);
        if (contract.getStatus() != ContractStatus.ACTIVE) {
            throw BusinessException.badRequest("Chỉ gia hạn được hợp đồng đang hiệu lực");
        }
        if (contract.getTerminatedAt() != null) {
            throw BusinessException.badRequest("Hợp đồng đã được duyệt kết thúc ngày " + contract.getTerminatedAt().toLocalDate() + ", không thể gia hạn");
        }
        if (!req.newEndDate().isAfter(contract.getEndDate())) {
            throw BusinessException.badRequest("Ngày kết thúc mới phải sau ngày kết thúc hiện tại (" + contract.getEndDate() + ")");
        }
        RoomAssignment assignment = assignmentRepository.findByStudentIdAndStatus(contract.getStudent().getId(), AssignmentStatus.ACTIVE)
                .orElseThrow(() -> BusinessException.badRequest("Sinh viên không còn phân phòng hiệu lực, không thể gia hạn"));
        if (!assignment.getRoom().acceptsResidents()) {
            throw BusinessException.badRequest("Phòng " + assignment.getRoom().getRoomCode() + " đang bảo trì hoặc ngừng sử dụng, không thể gia hạn");
        }
        ensureNoOverlap(contract.getStudent().getId(), contract.getStartDate(), req.newEndDate(), contract.getId());
        LocalDate oldEnd = contract.getEndDate();
        contract.setEndDate(req.newEndDate());
        record(contract, ContractAction.EXTEND, oldEnd.toString(), req.newEndDate().toString(), req.note());
        notifyStudent(contract, "CONTRACT_EXTENDED", "Hợp đồng được gia hạn",
                "Hợp đồng " + contract.getContractCode() + " gia hạn đến " + req.newEndDate());
        return toResponse(contract, assignment.getRoom().getRoomCode());
    }

    @Transactional
    public ContractResponse terminate(Long id, TerminateRequest req) {
        Contract contract = loadForUpdate(id);
        if (contract.getStatus() != ContractStatus.ACTIVE) {
            throw BusinessException.badRequest("Chỉ kết thúc được hợp đồng đang hiệu lực");
        }
        LocalDate date = req.terminatedDate();
        if (date.isBefore(contract.getStartDate()) || date.isAfter(contract.getEndDate())) {
            throw BusinessException.badRequest("Ngày kết thúc thực tế phải nằm trong thời hạn hợp đồng");
        }
        if (contract.getTerminatedAt() != null) {
            throw BusinessException.badRequest("Hợp đồng đã được duyệt kết thúc vào ngày " + contract.getTerminatedAt().toLocalDate());
        }
        boolean scheduled = date.isAfter(LocalDate.now(clock));
        if (!scheduled) requireNoDebt(contract.getId());
        String reason = req.reason().trim();
        contract.setTerminatedAt(date.atStartOfDay());
        contract.setTerminatedReason(reason);
        if (scheduled) {
            // Sinh viên xin trả phòng vào một ngày sắp tới: rút ngắn thời hạn, hợp đồng vẫn hiệu lực tới ngày đó
            // (hóa đơn kỳ cuối tính theo ngày), rồi ContractStatusJob tự chốt kết thúc và trả phòng.
            LocalDate oldEnd = contract.getEndDate();
            contract.setEndDate(date);
            record(contract, ContractAction.UPDATE, ContractStatus.ACTIVE.name(), ContractStatus.ACTIVE.name(),
                    "Duyệt kết thúc từ ngày " + date + " (hạn cũ " + oldEnd + "): " + reason);
            notifyStudent(contract, "CONTRACT_TERMINATE_SCHEDULED", "Hợp đồng sẽ kết thúc",
                    "Hợp đồng " + contract.getContractCode() + " được duyệt kết thúc ngày " + date + ". Hãy thanh toán đủ và trả phòng đúng hạn.");
            return toResponse(contract, currentRoomCode(contract.getStudent().getId()));
        }
        finishTermination(contract, date, reason);
        return toResponse(contract, null);
    }

    /** Công nợ còn lại của hợp đồng (các hóa đơn chưa hủy). */
    public BigDecimal debtOf(Long contractId) {
        return invoiceRepository.findActiveByContractId(contractId).stream()
                .map(Invoice::remainingAmount)
                .filter(v -> v.signum() > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Kết thúc ngay thì phải hết nợ; kết thúc vào ngày sắp tới thì sinh viên còn thời gian thanh toán (kỳ cuối tính theo ngày). */
    public void requireNoDebt(Long contractId) {
        BigDecimal debt = debtOf(contractId);
        if (debt.signum() > 0) {
            throw BusinessException.badRequest("Sinh viên còn nợ " + debt.stripTrailingZeros().toPlainString()
                    + " VNĐ theo hợp đồng này, cần thanh toán trước khi kết thúc");
        }
    }

    /** Chốt kết thúc: đổi trạng thái, kết thúc lượt ở, cập nhật phòng, báo sinh viên. */
    private void finishTermination(Contract contract, LocalDate date, String reason) {
        contract.setStatus(ContractStatus.TERMINATED);
        assignmentRepository.findByStudentIdAndStatus(contract.getStudent().getId(), AssignmentStatus.ACTIVE)
                .ifPresent(a -> {
                    a.setStatus(AssignmentStatus.ENDED);
                    a.setEndDate(date);
                    a.setReason("Trả phòng do kết thúc hợp đồng " + contract.getContractCode());
                    occupancyService.refreshStatus(a.getRoom());
                });
        record(contract, ContractAction.TERMINATE, ContractStatus.ACTIVE.name(), ContractStatus.TERMINATED.name(),
                date + ": " + reason);
        notifyStudent(contract, "CONTRACT_TERMINATED", "Hợp đồng đã kết thúc",
                "Hợp đồng " + contract.getContractCode() + " kết thúc ngày " + date + ". Lý do: " + reason);
    }

    @Transactional
    public ContractResponse cancel(Long id, CancelRequest req) {
        return cancel(id, req, false);
    }

    /**
     * Hủy hợp đồng nháp. releaseRoom = true khi chính sinh viên xin hủy (không ở nữa): kết thúc luôn lượt xếp phòng
     * để trả chỗ; false khi nhân viên hủy bản nháp lập sai (sinh viên vẫn giữ chỗ, lập lại hợp đồng khác).
     */
    @Transactional
    public ContractResponse cancel(Long id, CancelRequest req, boolean releaseRoom) {
        Contract contract = loadForUpdate(id);
        if (contract.getStatus() != ContractStatus.DRAFT) {
            throw BusinessException.badRequest("Chỉ hủy được hợp đồng bản nháp");
        }
        contract.setStatus(ContractStatus.CANCELLED);
        assignmentRepository.findByContractId(contract.getId()).forEach(a -> a.setContract(null));
        if (releaseRoom) {
            LocalDate today = LocalDate.now(clock);
            assignmentRepository.findByStudentIdAndStatus(contract.getStudent().getId(), AssignmentStatus.ACTIVE)
                    .ifPresent(a -> {
                        a.setStatus(AssignmentStatus.ENDED);
                        a.setEndDate(a.getStartDate().isAfter(today) ? a.getStartDate() : today);
                        a.setReason("Sinh viên xin hủy hợp đồng " + contract.getContractCode() + ", trả chỗ");
                        occupancyService.refreshStatus(a.getRoom());
                    });
        }
        record(contract, ContractAction.CANCEL, ContractStatus.DRAFT.name(), ContractStatus.CANCELLED.name(),
                req == null ? null : req.reason());
        notifyStudent(contract, "CONTRACT_CANCELLED", "Hợp đồng nháp đã bị hủy", "Hợp đồng " + contract.getContractCode() + " đã bị hủy");
        return toResponse(contract, currentRoomCode(contract.getStudent().getId()));
    }

    private void notifyStudent(Contract c, String type, String title, String message) {
        notifications.toStudent(c.getStudent().getId(), type, title, message, "contracts.html?id=" + c.getId());
    }

    @Transactional
    public int synchronizeStatuses() {
        LocalDate today = LocalDate.now(clock);
        int changed = 0;
        for (Contract c : contractRepository.findByStatusAndSignedAtIsNotNullAndStartDateLessThanEqual(ContractStatus.DRAFT, today)) {
            if (c.getEndDate().isBefore(today)) continue;
            c.setStatus(ContractStatus.ACTIVE);
            record(c, ContractAction.ACTIVATE, ContractStatus.DRAFT.name(), ContractStatus.ACTIVE.name(), "Đến ngày hiệu lực");
            changed++;
        }
        for (Contract c : contractRepository.findByStatusAndTerminatedAtLessThanEqual(ContractStatus.ACTIVE, today.atStartOfDay())) {
            finishTermination(c, c.getTerminatedAt().toLocalDate(), c.getTerminatedReason());
            changed++;
        }
        for (Contract c : contractRepository.findByStatusAndEndDateBefore(ContractStatus.ACTIVE, today)) {
            c.setStatus(ContractStatus.EXPIRED);
            record(c, ContractAction.EXPIRE, ContractStatus.ACTIVE.name(), ContractStatus.EXPIRED.name(), "Hết thời hạn hợp đồng");
            notifyStudent(c, "CONTRACT_EXPIRED", "Hợp đồng đã hết hạn", "Hợp đồng " + c.getContractCode() + " hết hạn ngày " + c.getEndDate());
            changed++;
        }
        return changed;
    }

    private Contract loadVisible(Long id) {
        Contract contract = contractRepository.findDetailById(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy hợp đồng"));
        AccountPrincipal user = currentUser.get();
        if (user.isStudent() && !contract.getStudent().getId().equals(user.studentId())) {
            throw BusinessException.forbidden("Bạn chỉ được xem hợp đồng của chính mình");
        }
        staffScope.requireStudent(contract.getStudent().getId());
        return contract;
    }

    private Contract loadForUpdate(Long id) {
        Contract contract = contractRepository.findDetailById(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy hợp đồng"));
        studentRepository.findByIdForUpdate(contract.getStudent().getId());
        staffScope.requireStudent(contract.getStudent().getId());
        return contract;
    }

    private void validateDates(LocalDate start, LocalDate end) {
        if (end.isBefore(start)) throw BusinessException.badRequest("Ngày kết thúc phải lớn hơn hoặc bằng ngày bắt đầu");
    }

    private void ensureNoOverlap(Long studentId, LocalDate start, LocalDate end, Long excludeId) {
        contractRepository.findOverlapCandidates(studentId, BLOCKING_STATUSES, start, end, excludeId).stream()
                .filter(c -> !c.effectiveEndDate().isBefore(start))
                .findFirst()
                .ifPresent(c -> {
                    throw BusinessException.conflict("Sinh viên đã có hợp đồng " + c.getContractCode() + " ("
                            + c.getStartDate() + " → " + c.effectiveEndDate() + ") chồng lấn thời hạn này");
                });
    }

    private String nextContractCode(LocalDate start) {
        String prefix = "HD" + start.getYear() + "-";
        long seq = contractRepository.count() + 1;
        String code;
        do {
            code = prefix + String.format("%04d", seq++);
        } while (contractRepository.existsByContractCode(code));
        return code;
    }

    private void record(Contract contract, ContractAction action, String oldValue, String newValue, String note) {
        ContractHistory h = new ContractHistory();
        h.setContract(contract);
        h.setAction(action);
        h.setOldValue(oldValue);
        h.setNewValue(newValue);
        h.setNote(StringUtils.hasText(note) ? note.trim() : null);
        h.setChangedBy(currentUserOrNull());
        h.setCreatedAt(LocalDateTime.now(clock));
        historyRepository.save(h);
    }

    private Account currentUserOrNull() {
        try {
            return currentUser.accountRef();
        } catch (BusinessException ex) {
            return null;
        }
    }

    private String describe(Contract c) {
        return "Mã " + c.getContractCode() + "; " + c.getStartDate() + " → " + c.getEndDate()
                + "; tiền phòng " + c.getMonthlyFee().stripTrailingZeros().toPlainString();
    }

    private Map<Long, String> currentRoomCodes() {
        return assignmentRepository.findAllActive().stream()
                .collect(Collectors.toMap(a -> a.getStudent().getId(), a -> a.getRoom().getRoomCode(), (a, b) -> a));
    }

    private String currentRoomCode(Long studentId) {
        return assignmentRepository.findByStudentIdAndStatus(studentId, AssignmentStatus.ACTIVE)
                .map(a -> a.getRoom().getRoomCode()).orElse(null);
    }

    ContractResponse toResponse(Contract c, String roomCode) {
        return toResponse(c, roomCode, Set.of());
    }

    ContractResponse toResponse(Contract c, String roomCode, Set<Long> studentsWithOpenContract) {
        LocalDate today = LocalDate.now(clock);
        boolean needsFollowUp = c.getStatus() == ContractStatus.EXPIRED && roomCode != null
                && !studentsWithOpenContract.contains(c.getStudent().getId());
        Long daysRemaining = null;
        boolean expiringSoon = false;
        if (c.getStatus() == ContractStatus.ACTIVE || c.getStatus() == ContractStatus.DRAFT) {
            daysRemaining = ChronoUnit.DAYS.between(today, c.getEndDate());
            expiringSoon = c.getStatus() == ContractStatus.ACTIVE && daysRemaining >= 0 && daysRemaining <= expiringDays;
        }
        Student s = c.getStudent();
        return new ContractResponse(c.getId(), c.getContractCode(), s.getId(), s.getStudentCode(), s.getFullName(), roomCode,
                c.getStartDate(), c.getEndDate(), c.getSignedAt(), c.getMonthlyFee(), c.getStatus(),
                c.getTerminatedAt(), c.getTerminatedReason(), daysRemaining, expiringSoon, needsFollowUp, c.getCreatedAt());
    }
}
