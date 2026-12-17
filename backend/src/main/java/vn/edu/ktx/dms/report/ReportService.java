package vn.edu.ktx.dms.report;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vn.edu.ktx.dms.common.BillingPeriods;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.domain.*;
import vn.edu.ktx.dms.report.ReportDtos.*;
import vn.edu.ktx.dms.security.StaffScope;
import vn.edu.ktx.dms.repository.*;
import vn.edu.ktx.dms.room.RoomOccupancyService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final StudentRepository studentRepository;
    private final RoomRepository roomRepository;
    private final RoomAssignmentRepository assignmentRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoiceItemRepository itemRepository;
    private final PaymentRepository paymentRepository;
    private final RoomOccupancyService occupancyService;
    private final Clock clock;
    private final StaffScope staffScope;

    @Transactional(readOnly = true)
    public StudentReport students(String faculty, String className) {
        Map<Long, String> activeRoom = assignmentRepository.findAllActive().stream()
                .collect(Collectors.toMap(a -> a.getStudent().getId(), a -> a.getRoom().getRoomCode(), (a, b) -> a));
        Set<Long> everAssigned = new HashSet<>(assignmentRepository.findStudentIdsEverAssigned());

        Set<String> scope = staffScope.buildings();
        Map<Long, String> buildingByStudent = scope == null ? Map.of() : staffScope.buildingByStudent();
        List<StudentRow> rows = studentRepository.findAll().stream()
                .filter(s -> StaffScope.allowsStudent(scope, buildingByStudent, s.getId()))
                .filter(s -> !StringUtils.hasText(faculty) || faculty.equalsIgnoreCase(s.getFaculty()))
                .filter(s -> !StringUtils.hasText(className) || className.equalsIgnoreCase(s.getClassName()))
                .sorted(Comparator.comparing(Student::getStudentCode))
                .map(s -> {
                    ResidencyGroup group;
                    if (activeRoom.containsKey(s.getId())) group = ResidencyGroup.RESIDING;
                    else if (everAssigned.contains(s.getId())) group = ResidencyGroup.ENDED;
                    else if (s.getStatus() == StudentStatus.ACTIVE) group = ResidencyGroup.UNASSIGNED;
                    else group = ResidencyGroup.INACTIVE;
                    return new StudentRow(s.getId(), s.getStudentCode(), s.getFullName(), s.getClassName(), s.getFaculty(),
                            s.getStatus().name(), group, activeRoom.get(s.getId()));
                })
                .toList();

        Map<ResidencyGroup, Long> counts = rows.stream().collect(Collectors.groupingBy(StudentRow::group, Collectors.counting()));
        Map<String, Long> byFaculty = rows.stream()
                .filter(r -> r.group() == ResidencyGroup.RESIDING)
                .collect(Collectors.groupingBy(r -> r.faculty() == null ? "Chưa rõ" : r.faculty(), TreeMap::new, Collectors.counting()));
        return new StudentReport(rows.size(),
                counts.getOrDefault(ResidencyGroup.RESIDING, 0L),
                counts.getOrDefault(ResidencyGroup.UNASSIGNED, 0L),
                counts.getOrDefault(ResidencyGroup.ENDED, 0L),
                counts.getOrDefault(ResidencyGroup.INACTIVE, 0L),
                byFaculty, rows);
    }

    @Transactional(readOnly = true)
    public RoomReport rooms(Integer floor, String roomType, RoomStatus status) {
        List<RoomRow> rows = roomRows(floor, roomType).stream()
                .filter(r -> status == null || r.status() == status)
                .toList();
        long availableCapacity = rows.stream()
                .filter(r -> r.status() != RoomStatus.MAINTENANCE && r.status() != RoomStatus.INACTIVE)
                .mapToLong(RoomRow::capacity).sum();
        long occupiedBeds = rows.stream()
                .filter(r -> r.status() != RoomStatus.MAINTENANCE && r.status() != RoomStatus.INACTIVE)
                .mapToLong(RoomRow::occupied).sum();
        BigDecimal rate = availableCapacity == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(occupiedBeds * 100L).divide(BigDecimal.valueOf(availableCapacity), 2, RoundingMode.HALF_UP);
        return new RoomReport(rows.size(),
                rows.stream().filter(r -> r.occupied() == 0 && r.status() != RoomStatus.MAINTENANCE && r.status() != RoomStatus.INACTIVE).count(),
                rows.stream().filter(r -> r.occupied() > 0).count(),
                rows.stream().filter(RoomRow::full).count(),
                rows.stream().filter(r -> r.status() == RoomStatus.MAINTENANCE).count(),
                rows.stream().filter(r -> r.status() == RoomStatus.INACTIVE).count(),
                availableCapacity, occupiedBeds, rate, rows);
    }

    @Transactional(readOnly = true)
    public List<RoomRow> availableRooms(Integer floor, String roomType, Integer minFree) {
        int threshold = minFree == null || minFree < 1 ? 1 : minFree;
        return roomRows(floor, roomType).stream()
                .filter(r -> r.status() != RoomStatus.MAINTENANCE && r.status() != RoomStatus.INACTIVE)
                .filter(r -> r.free() >= threshold)
                .toList();
    }

    @Transactional(readOnly = true)
    public FinanceReport finance(String fromPeriod, String toPeriod) {
        YearMonth to = StringUtils.hasText(toPeriod) ? BillingPeriods.parse(toPeriod) : YearMonth.now(clock);
        YearMonth from = StringUtils.hasText(fromPeriod) ? BillingPeriods.parse(fromPeriod) : to.minusMonths(5);
        if (from.isAfter(to)) throw BusinessException.badRequest("Kỳ bắt đầu phải trước hoặc bằng kỳ kết thúc");
        LocalDate today = LocalDate.now(clock);
        LocalDateTime asOf = LocalDateTime.now(clock);

        List<Invoice> all = invoiceRepository.findByPeriodRangeWithPayments(BillingPeriods.format(from), BillingPeriods.format(to));
        List<Invoice> billed = all.stream().filter(i -> i.getStatus() != InvoiceStatus.CANCELLED).toList();

        BigDecimal totalInvoiced = sum(billed, Invoice::getTotalAmount);
        BigDecimal paidOnInvoices = sum(billed, i -> paidUntil(i, asOf));
        BigDecimal outstanding = totalInvoiced.subtract(paidOnInvoices);
        BigDecimal overdue = sum(billed.stream().filter(i -> i.isOverdue(today)).toList(), i -> i.getTotalAmount().subtract(paidUntil(i, asOf)));
        BigDecimal collectionRate = totalInvoiced.signum() == 0 ? BigDecimal.ZERO
                : paidOnInvoices.multiply(BigDecimal.valueOf(100)).divide(totalInvoiced, 2, RoundingMode.HALF_UP);

        List<Payment> cash = paymentRepository.findPaidBetween(from.atDay(1).atStartOfDay(), to.plusMonths(1).atDay(1).atStartOfDay());
        BigDecimal cashCollected = cash.stream().map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<InvoiceStatus, Long> countByStatus = new EnumMap<>(InvoiceStatus.class);
        for (InvoiceStatus s : InvoiceStatus.values()) countByStatus.put(s, 0L);
        all.forEach(i -> countByStatus.merge(i.getStatus(), 1L, Long::sum));

        Map<FeeType, BigDecimal> byFeeType = new EnumMap<>(FeeType.class);
        for (FeeType t : FeeType.values()) byFeeType.put(t, BigDecimal.ZERO);
        if (!billed.isEmpty()) {
            itemRepository.findByInvoiceIds(billed.stream().map(Invoice::getId).toList())
                    .forEach(it -> byFeeType.merge(it.getFeeType(), it.getAmount(), BigDecimal::add));
        }

        List<MonthlyFinance> monthly = new ArrayList<>();
        for (YearMonth ym = from; !ym.isAfter(to); ym = ym.plusMonths(1)) {
            String p = BillingPeriods.format(ym);
            YearMonth month = ym;
            BigDecimal invoiced = sum(billed.stream().filter(i -> i.getBillingPeriod().equals(p)).toList(), Invoice::getTotalAmount);
            BigDecimal collected = cash.stream().filter(pay -> YearMonth.from(pay.getPaidAt()).equals(month))
                    .map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            monthly.add(new MonthlyFinance(p, invoiced, collected));
        }

        List<DebtorRow> debtors = billed.stream()
                .filter(i -> i.remainingAmount().signum() > 0)
                .sorted(Comparator.comparing(Invoice::getDueDate).thenComparing(Invoice::getInvoiceCode))
                .map(i -> new DebtorRow(i.getId(), i.getInvoiceCode(), i.getStudent().getId(), i.getStudent().getStudentCode(),
                        i.getStudent().getFullName(), i.getBillingPeriod(), i.getTotalAmount(), i.paidAmount(),
                        i.remainingAmount(), i.getDueDate(), i.getStatus(), i.isOverdue(today)))
                .toList();

        return new FinanceReport(BillingPeriods.format(from), BillingPeriods.format(to), today, totalInvoiced, paidOnInvoices,
                outstanding, overdue, collectionRate, cashCollected, countByStatus, byFeeType, monthly, debtors);
    }

    private List<RoomRow> roomRows(Integer floor, String roomType) {
        Map<Long, Long> occupancy = occupancyService.activeCountByRoom();
        Set<String> scope = staffScope.buildings();
        return roomRepository.findAll().stream()
                .filter(r -> StaffScope.allows(scope, r))
                .filter(r -> floor == null || floor.equals(r.getFloorNumber()))
                .filter(r -> !StringUtils.hasText(roomType) || roomType.equalsIgnoreCase(r.getRoomType()))
                .sorted(Comparator.comparing(Room::getRoomCode))
                .map(r -> {
                    long occupied = occupancy.getOrDefault(r.getId(), 0L);
                    long free = Math.max(0, r.getCapacity() - occupied);
                    boolean full = r.acceptsResidents() && occupied >= r.getCapacity();
                    return new RoomRow(r.getId(), r.getRoomCode(), r.getRoomName(), r.getRoomType(), r.getFloorNumber(),
                            r.getCapacity(), occupied, free, r.getStatus(), full);
                })
                .toList();
    }

    private static BigDecimal paidUntil(Invoice invoice, LocalDateTime asOf) {
        return invoice.getPayments().stream()
                .filter(p -> !p.getPaidAt().isAfter(asOf))
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal sum(List<Invoice> invoices, Function<Invoice, BigDecimal> mapper) {
        return invoices.stream().map(mapper).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
