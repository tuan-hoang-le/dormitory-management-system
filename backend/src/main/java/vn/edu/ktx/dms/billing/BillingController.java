package vn.edu.ktx.dms.billing;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.billing.BillingDtos.*;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.domain.InvoiceStatus;
import vn.edu.ktx.dms.domain.UtilityType;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class BillingController {

    private static final long GENERATE_WAIT_SECONDS = 30;

    private final UtilityReadingService readingService;
    private final InvoiceService invoiceService;
    private final ReentrantLock generateLock = new ReentrantLock(true);

    @GetMapping("/utility-readings")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public List<ReadingResponse> readings(@RequestParam String period) {
        return readingService.list(period);
    }

    @GetMapping("/utility-readings/previous")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public PreviousIndex previousReading(@RequestParam Long roomId, @RequestParam UtilityType type, @RequestParam String period) {
        return readingService.previous(roomId, type, period);
    }

    @PostMapping("/utility-readings")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public ReadingResponse recordReading(@Valid @RequestBody ReadingRequest body) {
        return readingService.record(body);
    }

    @GetMapping("/invoices")
    public List<InvoiceResponse> invoices(@RequestParam(required = false) InvoiceStatus status,
                                          @RequestParam(required = false) String period,
                                          @RequestParam(required = false) String q,
                                          @RequestParam(defaultValue = "false") boolean overdue) {
        return invoiceService.list(status, period, q, overdue);
    }

    /** Đoạn danh sách hóa đơn cho bảng tải dần. */
    @GetMapping("/invoices/page")
    public vn.edu.ktx.dms.common.PageResult<InvoiceResponse> invoicePage(@RequestParam(required = false) InvoiceStatus status,
                                             @RequestParam(required = false) String period,
                                             @RequestParam(required = false) String q,
                                             @RequestParam(defaultValue = "false") boolean overdue,
                                             @RequestParam(defaultValue = "0") int offset,
                                             @RequestParam(defaultValue = "40") int limit) {
        var all = invoiceService.list(null, period, q, overdue);
        return vn.edu.ktx.dms.common.PageResult.byStatus(all, i -> i.status().name(), status == null ? null : status.name(), offset, limit,
                java.util.Map.of("overdue", all.stream().filter(InvoiceResponse::overdue).count(),
                        "paid", all.stream().filter(i -> i.status() != InvoiceStatus.CANCELLED).map(InvoiceResponse::paidAmount).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add),
                        "debt", all.stream().filter(i -> i.status() != InvoiceStatus.CANCELLED).map(InvoiceResponse::remainingAmount).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add),
                        "claimed", all.stream().filter(i -> i.transferClaimedAt() != null && i.remainingAmount().signum() > 0).count()));
    }

    /** Đoạn lịch sử thanh toán (mới nhất trước), tìm theo mã hóa đơn / sinh viên / mã giao dịch. */
    @GetMapping("/payments/page")
    public vn.edu.ktx.dms.common.PageResult<PaymentResponse> paymentPage(@RequestParam(required = false) String q,
                                             @RequestParam(defaultValue = "0") int offset,
                                             @RequestParam(defaultValue = "40") int limit) {
        String k = q == null ? "" : q.trim().toLowerCase(java.util.Locale.ROOT);
        var rows = invoiceService.payments().stream()
                .filter(p -> k.isEmpty() || (String.valueOf(p.invoiceCode()) + " " + p.studentName() + " " + p.transactionCode())
                        .toLowerCase(java.util.Locale.ROOT).contains(k))
                .toList();
        return vn.edu.ktx.dms.common.PageResult.slice(rows, offset, limit, java.util.Map.of());
    }

    @GetMapping("/invoices/{id}")
    public InvoiceDetail invoice(@PathVariable Long id) {
        return invoiceService.detail(id);
    }

    @GetMapping("/invoices/{id}/payment-qr")
    public PaymentQr paymentQr(@PathVariable Long id) {
        return invoiceService.paymentQr(id);
    }

    @PostMapping("/invoices/generate")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public GenerateResult generate(@Valid @RequestBody GenerateRequest body) {
        if (!acquireGenerateLock()) {
            throw BusinessException.conflict("Đang có người lập hóa đơn, vui lòng thử lại sau ít phút");
        }
        try {
            return invoiceService.generate(body);
        } finally {
            generateLock.unlock();
        }
    }

    private boolean acquireGenerateLock() {
        try {
            return generateLock.tryLock(GENERATE_WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @PostMapping("/invoices/{id}/items")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public InvoiceDetail addItem(@PathVariable Long id, @Valid @RequestBody ItemRequest body) {
        return invoiceService.addItem(id, body);
    }

    @DeleteMapping("/invoices/{id}/items/{itemId}")
    @PreAuthorize("hasRole('ADMIN')")
    public InvoiceDetail removeItem(@PathVariable Long id, @PathVariable Long itemId) {
        return invoiceService.removeItem(id, itemId);
    }

    @PostMapping("/invoices/{id}/cancel")
    @PreAuthorize("hasRole('ADMIN')")
    public InvoiceDetail cancel(@PathVariable Long id) {
        return invoiceService.cancel(id);
    }

    @PostMapping("/invoices/{id}/payments")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public InvoiceDetail pay(@PathVariable Long id, @Valid @RequestBody PaymentRequest body) {
        return invoiceService.recordPayment(id, body);
    }

    @PostMapping("/invoices/{id}/claim-transfer")
    @PreAuthorize("hasRole('STUDENT')")
    public InvoiceDetail claimTransfer(@PathVariable Long id) {
        return invoiceService.claimTransfer(id);
    }

    @PostMapping("/invoices/{id}/confirm-transfer")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public InvoiceDetail confirmTransfer(@PathVariable Long id) {
        return invoiceService.confirmTransfer(id);
    }

    public record RejectTransferRequest(
            @jakarta.validation.constraints.NotBlank(message = "Vui lòng nhập lý do")
            @jakarta.validation.constraints.Size(max = 300, message = "Lý do tối đa 300 ký tự") String note) {
    }

    @PostMapping("/invoices/{id}/reject-transfer")
    @PreAuthorize("hasRole('STAFF')")
    public InvoiceDetail rejectTransfer(@PathVariable Long id, @Valid @RequestBody RejectTransferRequest body) {
        return invoiceService.rejectTransfer(id, body.note());
    }

    @GetMapping("/fees/candidates")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public List<FeeCandidate> feeCandidates(@RequestParam String billingPeriod) {
        return invoiceService.feeCandidates(billingPeriod);
    }

    @PostMapping("/fees/other")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public OtherFeeResult otherFee(@Valid @RequestBody OtherFeeRequest body) {
        return invoiceService.addOtherFee(body);
    }

    @GetMapping("/payments")
    public List<PaymentResponse> payments() {
        return invoiceService.payments();
    }
}
