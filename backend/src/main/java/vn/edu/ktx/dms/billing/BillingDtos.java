package vn.edu.ktx.dms.billing;

import jakarta.validation.constraints.*;
import vn.edu.ktx.dms.domain.FeeType;
import vn.edu.ktx.dms.domain.InvoiceStatus;
import vn.edu.ktx.dms.domain.PaymentMethod;
import vn.edu.ktx.dms.domain.UtilityType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class BillingDtos {

    private BillingDtos() {
    }

    public record ReadingRequest(
            @NotNull(message = "Vui lòng chọn phòng") Long roomId,
            @NotNull(message = "Vui lòng chọn loại chỉ số") UtilityType utilityType,
            @NotBlank(message = "Vui lòng nhập kỳ thanh toán") String billingPeriod,
            @DecimalMin(value = "0", message = "Chỉ số cũ không được âm") BigDecimal previousIndex,
            @NotNull(message = "Vui lòng nhập chỉ số mới")
            @DecimalMin(value = "0", message = "Chỉ số mới không được âm") BigDecimal currentIndex,
            @NotNull(message = "Vui lòng nhập đơn giá")
            @DecimalMin(value = "0", message = "Đơn giá không được âm") BigDecimal unitPrice) {
    }

    public record ReadingResponse(Long id, Long roomId, String roomCode, UtilityType utilityType, String billingPeriod,
                                  BigDecimal previousIndex, BigDecimal currentIndex, BigDecimal consumption,
                                  BigDecimal unitPrice, BigDecimal totalAmount, LocalDateTime createdAt) {
    }

    public record PreviousIndex(Long roomId, UtilityType utilityType, String billingPeriod,
                                BigDecimal previousIndex, String fromPeriod, BigDecimal lastUnitPrice) {
    }

    public record GenerateRequest(
            @NotBlank(message = "Vui lòng nhập kỳ thanh toán") String billingPeriod,
            LocalDate dueDate) {
    }

    public record GenerateResult(String billingPeriod, int created, List<String> skipped, List<String> warnings,
                                 List<InvoiceResponse> invoices) {
    }

    public record ItemRequest(
            @NotBlank(message = "Vui lòng nhập tên khoản phí") @Size(max = 255) String description,
            @NotNull(message = "Vui lòng nhập số tiền")
            @DecimalMin(value = "0", inclusive = false, message = "Số tiền phải lớn hơn 0") BigDecimal amount) {
    }

    public record OtherFeeRequest(
            @NotBlank(message = "Vui lòng nhập kỳ thanh toán") String billingPeriod,
            @NotBlank(message = "Vui lòng nhập tên khoản phí") @Size(max = 255) String description,
            @NotNull(message = "Vui lòng nhập số tiền")
            @DecimalMin(value = "0", inclusive = false, message = "Số tiền phải lớn hơn 0") BigDecimal amount,
            @NotEmpty(message = "Vui lòng chọn ít nhất một sinh viên")
            @Size(max = 5000, message = "Tối đa 5000 sinh viên mỗi lần") List<@NotNull Long> studentIds) {
    }

    public enum FeeState { OK, NO_INVOICE, LOCKED }

    public record FeeCandidate(Long studentId, String studentCode, String fullName, String priorityLabel,
                               Long roomId, String roomCode, FeeState state) {
    }

    public record OtherFeeResult(int applied, List<String> skipped) {
    }

    public record PaymentRequest(
            @NotNull(message = "Vui lòng nhập số tiền")
            @DecimalMin(value = "0", inclusive = false, message = "Số tiền phải lớn hơn 0") BigDecimal amount,
            @NotNull(message = "Vui lòng chọn phương thức thanh toán") PaymentMethod paymentMethod,
            LocalDateTime paidAt,
            @Size(max = 100) String transactionCode) {
    }

    public record InvoiceResponse(Long id, String invoiceCode, Long studentId, String studentCode, String studentName,
                                  String billingPeriod, BigDecimal totalAmount, BigDecimal paidAmount,
                                  BigDecimal remainingAmount, LocalDate dueDate, InvoiceStatus status,
                                  boolean overdue, LocalDateTime createdAt, LocalDateTime transferClaimedAt) {
    }

    public record ItemResponse(Long id, FeeType feeType, String description, BigDecimal quantity,
                               BigDecimal unitPrice, BigDecimal amount) {
    }

    public record PaymentResponse(Long id, Long invoiceId, String invoiceCode, String studentName, BigDecimal amount,
                                  PaymentMethod paymentMethod, LocalDateTime paidAt, String transactionCode,
                                  String recordedBy) {
    }

    /** Thông tin chuyển khoản kèm ảnh mã VietQR (quét bằng app ngân hàng bất kỳ). */
    public record PaymentQr(String invoiceCode, BigDecimal amount, String bankName, String accountNo,
                            String accountName, String transferContent, String imageUrl) {
    }

    public record InvoiceDetail(InvoiceResponse invoice, String contractCode, List<ItemResponse> items,
                                List<PaymentResponse> payments) {
    }
}
