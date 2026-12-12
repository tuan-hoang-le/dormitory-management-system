package vn.edu.ktx.dms.billing;

import lombok.RequiredArgsConstructor;
import java.nio.charset.StandardCharsets;
import java.net.URLEncoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vn.edu.ktx.dms.billing.BillingDtos.*;
import vn.edu.ktx.dms.common.BillingPeriods;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.domain.*;
import vn.edu.ktx.dms.repository.*;
import vn.edu.ktx.dms.security.AccountPrincipal;
import vn.edu.ktx.dms.security.CurrentUser;
import vn.edu.ktx.dms.security.StaffScope;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
public class InvoiceService {

    private static final List<ContractStatus> BILLABLE = List.of(ContractStatus.ACTIVE, ContractStatus.EXPIRED, ContractStatus.TERMINATED);

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final ContractRepository contractRepository;
    private final RoomAssignmentRepository assignmentRepository;
    private final UtilityReadingRepository readingRepository;
    private final CurrentUser currentUser;
    private final vn.edu.ktx.dms.notification.NotificationService notifications;
    private final StaffScope staffScope;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<InvoiceResponse> list(InvoiceStatus status, String period, String keyword, boolean overdueOnly) {
        String q = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        LocalDate today = LocalDate.now(clock);
        return visibleInvoices().stream()
                .filter(i -> status == null || i.getStatus() == status)
                .filter(i -> !StringUtils.hasText(period) || i.getBillingPeriod().equals(period.trim()))
                .filter(i -> !overdueOnly || i.isOverdue(today))
                .filter(i -> q.isEmpty()
                        || i.getInvoiceCode().toLowerCase(Locale.ROOT).contains(q)
                        || i.getContract().getContractCode().toLowerCase(Locale.ROOT).contains(q)
                        || i.getStudent().getStudentCode().toLowerCase(Locale.ROOT).contains(q)
                        || i.getStudent().getFullName().toLowerCase(Locale.ROOT).contains(q))
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public InvoiceDetail detail(Long id) {
        Invoice invoice = invoiceRepository.findDetailById(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy hóa đơn"));
        AccountPrincipal user = currentUser.get();
        if (user.isStudent() && !invoice.getStudent().getId().equals(user.studentId())) {
            throw BusinessException.forbidden("Bạn chỉ được xem hóa đơn của chính mình");
        }
        staffScope.requireStudent(invoice.getStudent().getId());
        List<ItemResponse> items = invoice.getItems().stream()
                .map(it -> new ItemResponse(it.getId(), it.getFeeType(), it.getDescription(), it.getQuantity(), it.getUnitPrice(), it.getAmount()))
                .toList();
        List<PaymentResponse> payments = paymentRepository.findByInvoiceId(id).stream().map(this::toPayment).toList();
        return new InvoiceDetail(toResponse(invoice), invoice.getContract().getContractCode(), items, payments);
    }

    @Value("${app.payment.bank-bin}")
    private String bankBin;
    @Value("${app.payment.bank-name}")
    private String bankName;
    @Value("${app.payment.account-no}")
    private String bankAccountNo;
    @Value("${app.payment.account-name}")
    private String bankAccountName;

    /** Mã VietQR cho số tiền còn nợ; nội dung chuyển khoản là mã hóa đơn để đối soát. */
    @Transactional(readOnly = true)
    public PaymentQr paymentQr(Long id) {
        InvoiceDetail detail = detail(id);
        InvoiceResponse inv = detail.invoice();
        if (inv.status() == InvoiceStatus.CANCELLED) throw BusinessException.badRequest("Hóa đơn đã bị hủy");
        if (inv.remainingAmount().signum() <= 0) throw BusinessException.badRequest("Hóa đơn đã được thanh toán đủ");
        String content = "KTX " + inv.invoiceCode();
        String amount = inv.remainingAmount().setScale(0, RoundingMode.HALF_UP).toPlainString();
        String url = "https://img.vietqr.io/image/" + bankBin + "-" + bankAccountNo + "-compact2.png"
                + "?amount=" + amount
                + "&addInfo=" + URLEncoder.encode(content, StandardCharsets.UTF_8)
                + "&accountName=" + URLEncoder.encode(bankAccountName, StandardCharsets.UTF_8);
        return new PaymentQr(inv.invoiceCode(), new BigDecimal(amount), bankName, bankAccountNo, bankAccountName, content, url);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> payments() {
        return visibleInvoices().stream()
                .flatMap(i -> i.getPayments().stream())
                .sorted(Comparator.comparing(Payment::getPaidAt).reversed())
                .map(this::toPayment)
                .toList();
    }

    @Transactional
    public GenerateResult generate(GenerateRequest req) {
        YearMonth ym = BillingPeriods.parse(req.billingPeriod());
        String period = BillingPeriods.format(ym);
        LocalDate periodStart = ym.atDay(1);
        LocalDate periodEnd = ym.atEndOfMonth();
        LocalDate dueDate = req.dueDate() != null ? req.dueDate() : ym.plusMonths(1).atDay(10);
        if (dueDate.isBefore(periodStart)) throw BusinessException.badRequest("Hạn thanh toán không được trước kỳ thanh toán");

        List<String> skipped = new ArrayList<>();
        Set<String> warnings = new LinkedHashSet<>();
        List<Invoice> created = new ArrayList<>();
        Map<String, Optional<UtilityReading>> readingCache = new HashMap<>();
        Map<Long, List<RoomAssignment>> occupantsCache = new HashMap<>();

        Set<String> scope = staffScope.buildings();
        Map<Long, String> buildingByStudent = scope == null ? Map.of() : staffScope.buildingByStudent();
        List<Contract> contracts = contractRepository.findBillable(BILLABLE, periodStart, periodEnd).stream()
                .filter(c -> StaffScope.allowsStudent(scope, buildingByStudent, c.getStudent().getId()))
                .filter(c -> !c.effectiveEndDate().isBefore(periodStart))
                .sorted(Comparator.comparing(Contract::getContractCode))
                .toList();
        int sequence = 1;
        for (Contract contract : contracts) {
            Student student = contract.getStudent();
            contractRepository.findByIdForUpdate(contract.getId());
            if (invoiceRepository.existsByContractIdAndBillingPeriodAndStatusNot(contract.getId(), period, InvoiceStatus.CANCELLED)) {
                skipped.add(contract.getContractCode() + " (" + student.getFullName() + "): đã có hóa đơn kỳ " + period);
                continue;
            }
            Invoice invoice = new Invoice();
            invoice.setStudent(student);
            invoice.setContract(contract);
            invoice.setBillingPeriod(period);
            invoice.setDueDate(dueDate);
            invoice.setStatus(InvoiceStatus.UNPAID);
            invoice.setCreatedBy(currentUser.accountRef());
            sequence = assignCode(invoice, ym, sequence);

            addRoomFee(invoice, contract, ym);
            for (RoomAssignment stay : assignmentRepository.findForStudentDuring(student.getId(), periodStart, periodEnd)) {
                Room room = stay.getRoom();
                LocalDate chargeFrom = max(stay.getStartDate(), contract.getStartDate());
                LocalDate chargeTo = stay.getEndDate() == null ? contract.effectiveEndDate() : min(stay.getEndDate(), contract.effectiveEndDate());
                if (overlapDays(chargeFrom, chargeTo, ym) <= 0) continue;
                for (UtilityType type : UtilityType.values()) {
                    Optional<UtilityReading> reading = readingCache.computeIfAbsent(room.getId() + ":" + type,
                            k -> readingRepository.findByRoomIdAndUtilityTypeAndBillingPeriod(room.getId(), type, period));
                    if (reading.isEmpty()) {
                        warnings.add("Phòng " + room.getRoomCode() + " chưa có chỉ số " + utilityLabel(type) + " kỳ " + period);
                        continue;
                    }
                    List<RoomAssignment> occupants = occupantsCache.computeIfAbsent(room.getId(),
                            k -> assignmentRepository.findInRoomDuring(room.getId(), periodStart, periodEnd));
                    addUtilityFee(invoice, reading.get(), chargeFrom, chargeTo, occupants, ym);
                }
            }
            Invoice saved = invoiceRepository.save(invoice);
            created.add(saved);
            notifications.toStudent(student.getId(), "INVOICE_NEW", "Hóa đơn kỳ " + period,
                    "Hóa đơn " + saved.getInvoiceCode() + ": " + formatMoney(saved.getTotalAmount()) + " VNĐ, hạn " + dueDate,
                    "payments.html?id=" + saved.getId());
        }
        if (contracts.isEmpty()) warnings.add("Không có hợp đồng nào cần lập hóa đơn trong kỳ " + period);
        return new GenerateResult(period, created.size(), skipped, new ArrayList<>(warnings),
                created.stream().map(this::toResponse).toList());
    }

    @Transactional
    public InvoiceDetail addItem(Long invoiceId, ItemRequest req) {
        Invoice invoice = lockEditable(invoiceId);
        invoice.addItem(InvoiceItem.of(FeeType.OTHER, req.description().trim(), BigDecimal.ONE, req.amount(), req.amount()));
        invoiceRepository.flush();
        return detail(invoice.getId());
    }

    @Transactional
    public InvoiceDetail removeItem(Long invoiceId, Long itemId) {
        Invoice invoice = lockEditable(invoiceId);
        InvoiceItem item = invoice.getItems().stream().filter(i -> i.getId().equals(itemId)).findFirst()
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy khoản phí"));
        if (item.getFeeType() != FeeType.OTHER) {
            throw BusinessException.badRequest("Chỉ được xóa khoản phí khác; tiền phòng, điện, nước được tính tự động");
        }
        invoice.getItems().remove(item);
        invoice.recalculateTotal();
        invoiceRepository.flush();
        return detail(invoice.getId());
    }

    @Transactional
    public OtherFeeResult addOtherFee(OtherFeeRequest req) {
        YearMonth ym = BillingPeriods.parse(req.billingPeriod());
        String period = BillingPeriods.format(ym);
        Set<Long> studentIds = new LinkedHashSet<>();
        if (req.studentIds() != null) studentIds.addAll(req.studentIds());
        if (req.roomId() != null) {
            assignmentRepository.findInRoomDuring(req.roomId(), ym.atDay(1), ym.atEndOfMonth())
                    .forEach(a -> studentIds.add(a.getStudent().getId()));
        }
        if (studentIds.isEmpty()) throw BusinessException.badRequest("Vui lòng chọn sinh viên hoặc phòng áp dụng khoản phí");

        int applied = 0;
        List<String> skipped = new ArrayList<>();
        Set<String> scope = staffScope.buildings();
        Map<Long, String> buildingByStudent = scope == null ? Map.of() : staffScope.buildingByStudent();
        for (Long studentId : studentIds) {
            if (!StaffScope.allowsStudent(scope, buildingByStudent, studentId)) {
                skipped.add("Sinh viên #" + studentId + ": ngoài khu bạn phụ trách");
                continue;
            }
            List<Invoice> invoices = invoiceRepository.findOpenByStudentAndPeriod(studentId, period);
            if (invoices.isEmpty()) {
                skipped.add("Sinh viên #" + studentId + ": chưa có hóa đơn kỳ " + period);
                continue;
            }
            Invoice invoice = invoiceRepository.findByIdForUpdate(invoices.get(0).getId()).orElseThrow();
            if (invoice.getStatus() != InvoiceStatus.UNPAID || !invoice.getPayments().isEmpty()) {
                skipped.add(invoice.getInvoiceCode() + ": đã ghi nhận thanh toán, không thể thêm khoản phí");
                continue;
            }
            invoice.addItem(InvoiceItem.of(FeeType.OTHER, req.description().trim(), BigDecimal.ONE, req.amount(), req.amount()));
            applied++;
        }
        return new OtherFeeResult(applied, skipped);
    }

    @Transactional
    public InvoiceDetail cancel(Long invoiceId) {
        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy hóa đơn"));
        staffScope.requireStudent(invoice.getStudent().getId());
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) throw BusinessException.badRequest("Hóa đơn đã bị hủy trước đó");
        if (!invoice.getPayments().isEmpty()) {
            throw BusinessException.badRequest("Hóa đơn đã có thanh toán, không thể hủy");
        }
        invoice.setStatus(InvoiceStatus.CANCELLED);
        invoiceRepository.flush();
        notifications.toStudent(invoice.getStudent().getId(), "INVOICE_CANCELLED", "Hóa đơn đã bị hủy",
                "Hóa đơn " + invoice.getInvoiceCode() + " kỳ " + invoice.getBillingPeriod() + " đã bị hủy", "payments.html?id=" + invoice.getId());
        return detail(invoice.getId());
    }

    @Transactional
    public InvoiceDetail recordPayment(Long invoiceId, PaymentRequest req) {
        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy hóa đơn"));
        staffScope.requireStudent(invoice.getStudent().getId());
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) throw BusinessException.badRequest("Hóa đơn đã bị hủy");
        if (invoice.getStatus() == InvoiceStatus.PAID) throw BusinessException.badRequest("Hóa đơn đã được thanh toán đủ");
        BigDecimal remaining = invoice.remainingAmount();
        if (req.amount().compareTo(remaining) > 0) {
            throw BusinessException.badRequest("Số tiền thanh toán vượt quá số tiền còn nợ (" + formatMoney(remaining) + " VNĐ)");
        }
        String txCode = StringUtils.hasText(req.transactionCode()) ? req.transactionCode().trim() : null;
        if (req.paymentMethod() == PaymentMethod.BANK_TRANSFER && txCode == null) {
            throw BusinessException.badRequest("Thanh toán chuyển khoản phải có mã giao dịch");
        }
        if (txCode != null && paymentRepository.existsByTransactionCode(txCode)) {
            throw BusinessException.conflict("Mã giao dịch " + txCode + " đã được ghi nhận trước đó");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime paidAt = req.paidAt() != null ? req.paidAt() : now;
        if (paidAt.isAfter(now)) throw BusinessException.badRequest("Thời điểm thanh toán không được ở tương lai");

        Payment payment = new Payment();
        payment.setInvoice(invoice);
        payment.setAmount(req.amount());
        payment.setPaymentMethod(req.paymentMethod());
        payment.setPaidAt(paidAt);
        payment.setTransactionCode(txCode);
        payment.setRecordedBy(currentUser.accountRef());
        payment.setCreatedAt(now);
        paymentRepository.save(payment);
        invoice.getPayments().add(payment);
        invoice.refreshPaymentStatus();
        if (invoice.getStatus() == InvoiceStatus.PAID) invoice.setTransferClaimedAt(null);
        invoiceRepository.flush();
        notifications.toStudent(invoice.getStudent().getId(), "PAYMENT_RECORDED", "Đã ghi nhận thanh toán",
                formatMoney(req.amount()) + " VNĐ cho hóa đơn " + invoice.getInvoiceCode()
                        + (invoice.getStatus() == InvoiceStatus.PAID ? " — đã thanh toán đủ" : ", còn nợ " + formatMoney(invoice.remainingAmount()) + " VNĐ"),
                "payments.html?id=" + invoice.getId());
        return detail(invoice.getId());
    }

    /** Sinh viên quét VietQR xong bấm "Tôi đã thanh toán": hóa đơn chuyển sang chờ xác nhận, nhân viên phụ trách được báo. */
    @Transactional
    public InvoiceDetail claimTransfer(Long invoiceId) {
        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy hóa đơn"));
        if (!invoice.getStudent().getId().equals(currentUser.requireStudentId())) {
            throw BusinessException.forbidden("Bạn chỉ được báo thanh toán cho hóa đơn của chính mình");
        }
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) throw BusinessException.badRequest("Hóa đơn đã bị hủy");
        if (invoice.remainingAmount().signum() <= 0) throw BusinessException.badRequest("Hóa đơn đã được thanh toán đủ");
        if (invoice.getTransferClaimedAt() == null) {
            invoice.setTransferClaimedAt(LocalDateTime.now(clock));
            String building = staffScope.buildingByStudent().get(invoice.getStudent().getId());
            notifications.toBuildingTeam(building, "PAYMENT_CLAIMED", "Sinh viên báo đã chuyển khoản",
                    invoice.getStudent().getFullName() + " báo đã chuyển " + formatMoney(invoice.remainingAmount())
                            + " VNĐ cho hóa đơn " + invoice.getInvoiceCode() + ". Kiểm tra tài khoản rồi xác nhận.",
                    "payments.html?id=" + invoice.getId());
        }
        invoiceRepository.flush();
        return detail(invoice.getId());
    }

    /** Nhân viên/quản trị viên xác nhận đã nhận đủ tiền chuyển khoản VietQR: ghi nhận thanh toán số còn nợ, hóa đơn chuyển "Đã thanh toán". */
    @Transactional
    public InvoiceDetail confirmTransfer(Long invoiceId) {
        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy hóa đơn"));
        BigDecimal remaining = invoice.remainingAmount();
        String txCode = "VIETQR-" + invoice.getInvoiceCode() + "-" + (invoice.getPayments().size() + 1);
        return recordPayment(invoiceId, new PaymentRequest(remaining, PaymentMethod.BANK_TRANSFER, null, txCode));
    }

    private List<Invoice> visibleInvoices() {
        AccountPrincipal user = currentUser.get();
        if (user.isStudent()) return invoiceRepository.findByStudentIdWithPayments(currentUser.requireStudentId());
        List<Invoice> all = invoiceRepository.findAllWithStudentAndPayments();
        Set<String> scope = staffScope.buildings();
        if (scope == null) return all;
        Map<Long, String> buildingByStudent = staffScope.buildingByStudent();
        return all.stream().filter(i -> StaffScope.allowsStudent(scope, buildingByStudent, i.getStudent().getId())).toList();
    }

    private Invoice lockEditable(Long invoiceId) {
        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy hóa đơn"));
        staffScope.requireStudent(invoice.getStudent().getId());
        if (invoice.getStatus() != InvoiceStatus.UNPAID || !invoice.getPayments().isEmpty()) {
            throw BusinessException.badRequest("Chỉ điều chỉnh khoản phí khi hóa đơn chưa ghi nhận thanh toán");
        }
        return invoice;
    }

    private int assignCode(Invoice invoice, YearMonth ym, int sequence) {
        String prefix = "INV" + ym.getYear() + String.format("%02d", ym.getMonthValue()) + "-";
        String code;
        do {
            code = prefix + String.format("%04d", sequence++);
        } while (invoiceRepository.existsByInvoiceCode(code));
        invoice.setInvoiceCode(code);
        return sequence;
    }

    private void addRoomFee(Invoice invoice, Contract contract, YearMonth ym) {
        long days = overlapDays(contract.getStartDate(), contract.effectiveEndDate(), ym);
        int monthDays = ym.lengthOfMonth();
        BigDecimal fee = contract.getMonthlyFee();
        String label = "Tiền phòng tháng " + monthLabel(ym);
        if (days >= monthDays) {
            invoice.addItem(InvoiceItem.of(FeeType.ROOM, label, BigDecimal.ONE, fee, fee));
            return;
        }
        BigDecimal ratio = BigDecimal.valueOf(days).divide(BigDecimal.valueOf(monthDays), 2, RoundingMode.HALF_UP);
        BigDecimal amount = fee.multiply(BigDecimal.valueOf(days)).divide(BigDecimal.valueOf(monthDays), 0, RoundingMode.HALF_UP);
        invoice.addItem(InvoiceItem.of(FeeType.ROOM, label + " (" + days + "/" + monthDays + " ngày)", ratio, fee, amount));
    }

    private static LocalDate max(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    private static LocalDate min(LocalDate a, LocalDate b) {
        return a.isBefore(b) ? a : b;
    }

    private void addUtilityFee(Invoice invoice, UtilityReading reading, LocalDate chargeFrom, LocalDate chargeTo,
                               List<RoomAssignment> occupants, YearMonth ym) {
        long myDays = overlapDays(chargeFrom, chargeTo, ym);
        long totalDays = occupants.stream().mapToLong(a -> overlapDays(a.getStartDate(), a.getEndDate(), ym)).sum();
        if (myDays <= 0 || totalDays <= 0) return;
        BigDecimal share = reading.totalAmount().multiply(BigDecimal.valueOf(myDays))
                .divide(BigDecimal.valueOf(totalDays), 0, RoundingMode.HALF_UP);
        BigDecimal quantity = reading.consumption().multiply(BigDecimal.valueOf(myDays))
                .divide(BigDecimal.valueOf(totalDays), 2, RoundingMode.HALF_UP);
        int monthDays = ym.lengthOfMonth();
        boolean evenSplit = occupants.stream().allMatch(a -> overlapDays(a.getStartDate(), a.getEndDate(), ym) == monthDays);
        String splitText = evenSplit ? "chia đều " + occupants.size() + " người" : "chia theo số ngày ở";
        boolean electricity = reading.getUtilityType() == UtilityType.ELECTRICITY;
        String description = (electricity ? "Tiền điện" : "Tiền nước")
                + " phòng " + reading.getRoom().getRoomCode() + " tháng " + monthLabel(ym)
                + " (" + reading.consumption().stripTrailingZeros().toPlainString() + (electricity ? " kWh, " : " m³, ")
                + splitText + ")";
        invoice.addItem(InvoiceItem.of(electricity ? FeeType.ELECTRICITY : FeeType.WATER, description, quantity,
                reading.getUnitPrice(), share));
    }

    static long overlapDays(LocalDate start, LocalDate end, YearMonth ym) {
        LocalDate monthStart = ym.atDay(1);
        LocalDate monthEnd = ym.atEndOfMonth();
        LocalDate from = start.isAfter(monthStart) ? start : monthStart;
        LocalDate effectiveEnd = end == null ? monthEnd : end;
        LocalDate to = effectiveEnd.isBefore(monthEnd) ? effectiveEnd : monthEnd;
        return to.isBefore(from) ? 0 : ChronoUnit.DAYS.between(from, to) + 1;
    }

    private static String monthLabel(YearMonth ym) {
        return String.format("%02d/%d", ym.getMonthValue(), ym.getYear());
    }

    private static String utilityLabel(UtilityType type) {
        return type == UtilityType.ELECTRICITY ? "điện" : "nước";
    }

    private static String formatMoney(BigDecimal value) {
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")).format(value);
    }

    InvoiceResponse toResponse(Invoice i) {
        BigDecimal paid = i.paidAmount();
        BigDecimal remaining = i.getStatus() == InvoiceStatus.CANCELLED ? BigDecimal.ZERO : i.getTotalAmount().subtract(paid);
        Student s = i.getStudent();
        return new InvoiceResponse(i.getId(), i.getInvoiceCode(), s.getId(), s.getStudentCode(), s.getFullName(),
                i.getBillingPeriod(), i.getTotalAmount(), paid, remaining, i.getDueDate(), i.getStatus(),
                i.isOverdue(LocalDate.now(clock)), i.getCreatedAt(), i.getTransferClaimedAt());
    }

    private PaymentResponse toPayment(Payment p) {
        Invoice invoice = p.getInvoice();
        return new PaymentResponse(p.getId(), invoice.getId(), invoice.getInvoiceCode(), invoice.getStudent().getFullName(),
                p.getAmount(), p.getPaymentMethod(), p.getPaidAt(), p.getTransactionCode(),
                p.getRecordedBy() == null ? null : p.getRecordedBy().getFullName());
    }
}
