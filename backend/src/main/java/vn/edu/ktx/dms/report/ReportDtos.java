package vn.edu.ktx.dms.report;

import vn.edu.ktx.dms.domain.FeeType;
import vn.edu.ktx.dms.domain.InvoiceStatus;
import vn.edu.ktx.dms.domain.RoomStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class ReportDtos {

    private ReportDtos() {
    }

    public enum ResidencyGroup { RESIDING, UNASSIGNED, ENDED, INACTIVE }

    public record StudentRow(Long id, String studentCode, String fullName, String className, String faculty,
                             String status, ResidencyGroup group, String roomCode) {
    }

    public record StudentReport(long total, long residing, long unassigned, long ended, long inactive,
                                Map<String, Long> residingByFaculty, List<StudentRow> students) {
    }

    public record RoomRow(Long id, String roomCode, String roomName, String roomType, Integer floorNumber,
                          int capacity, long occupied, long free, RoomStatus status, boolean full) {
    }

    public record RoomReport(long totalRooms, long emptyRooms, long occupiedRooms, long fullRooms,
                             long maintenanceRooms, long inactiveRooms, long availableCapacity, long occupiedBeds,
                             BigDecimal utilizationRate, List<RoomRow> rooms) {
    }

    public record MonthlyFinance(String period, BigDecimal invoiced, BigDecimal collected) {
    }

    public record DebtorRow(Long invoiceId, String invoiceCode, Long studentId, String studentCode, String studentName,
                            String billingPeriod, BigDecimal totalAmount, BigDecimal paidAmount,
                            BigDecimal remainingAmount, LocalDate dueDate, InvoiceStatus status, boolean overdue) {
    }

    public record FinanceReport(String fromPeriod, String toPeriod, LocalDate asOf,
                                BigDecimal totalInvoiced, BigDecimal paidOnInvoices, BigDecimal outstanding,
                                BigDecimal overdueAmount, BigDecimal collectionRate, BigDecimal cashCollected,
                                Map<InvoiceStatus, Long> invoiceCountByStatus, Map<FeeType, BigDecimal> invoicedByFeeType,
                                List<MonthlyFinance> monthly, List<DebtorRow> debtors) {
    }
}
