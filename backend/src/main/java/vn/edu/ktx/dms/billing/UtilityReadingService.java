package vn.edu.ktx.dms.billing;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.ktx.dms.billing.BillingDtos.PreviousIndex;
import vn.edu.ktx.dms.billing.BillingDtos.ReadingRequest;
import vn.edu.ktx.dms.billing.BillingDtos.ReadingResponse;
import vn.edu.ktx.dms.common.BillingPeriods;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.domain.Room;
import vn.edu.ktx.dms.domain.UtilityReading;
import vn.edu.ktx.dms.domain.UtilityType;
import vn.edu.ktx.dms.repository.InvoiceRepository;
import vn.edu.ktx.dms.repository.RoomAssignmentRepository;
import vn.edu.ktx.dms.repository.RoomRepository;
import vn.edu.ktx.dms.repository.UtilityReadingRepository;
import vn.edu.ktx.dms.security.CurrentUser;
import vn.edu.ktx.dms.security.StaffScope;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UtilityReadingService {

    private final UtilityReadingRepository readingRepository;
    private final RoomRepository roomRepository;
    private final InvoiceRepository invoiceRepository;
    private final RoomAssignmentRepository assignmentRepository;
    private final CurrentUser currentUser;
    private final StaffScope staffScope;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<ReadingResponse> list(String period) {
        String p = BillingPeriods.format(BillingPeriods.parse(period));
        Set<String> scope = staffScope.buildings();
        return readingRepository.findByBillingPeriod(p).stream()
                .filter(r -> StaffScope.allows(scope, r.getRoom()))
                .map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PreviousIndex previous(Long roomId, UtilityType type, String period) {
        String p = BillingPeriods.format(BillingPeriods.parse(period));
        Optional<UtilityReading> prev = readingRepository
                .findFirstByRoomIdAndUtilityTypeAndBillingPeriodLessThanOrderByBillingPeriodDesc(roomId, type, p);
        return new PreviousIndex(roomId, type, p,
                prev.map(UtilityReading::getCurrentIndex).orElse(null),
                prev.map(UtilityReading::getBillingPeriod).orElse(null),
                prev.map(UtilityReading::getUnitPrice).orElse(null));
    }

    @Transactional
    public ReadingResponse record(ReadingRequest req) {
        String period = BillingPeriods.format(BillingPeriods.parse(req.billingPeriod()));
        Room room = roomRepository.findById(req.roomId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy phòng"));
        staffScope.require(room);
        if (readingRepository.existsByRoomIdAndUtilityTypeAndBillingPeriodGreaterThan(room.getId(), req.utilityType(), period)) {
            throw BusinessException.conflict("Phòng " + room.getRoomCode() + " đã có chỉ số của kỳ sau " + period
                    + ", không thể ghi hoặc sửa chỉ số kỳ này vì sẽ làm sai chỉ số cũ của kỳ sau");
        }
        YearMonth ym = BillingPeriods.parse(period);
        Set<Long> occupants = assignmentRepository.findInRoomDuring(room.getId(), ym.atDay(1), ym.atEndOfMonth()).stream()
                .map(a -> a.getStudent().getId())
                .collect(Collectors.toSet());
        if (!occupants.isEmpty() && invoiceRepository.existsOpenForStudentsInPeriod(occupants, period)) {
            throw BusinessException.conflict("Sinh viên phòng " + room.getRoomCode() + " đã được lập hóa đơn kỳ " + period
                    + ". Hãy hủy các hóa đơn đó (khi chưa thu tiền) rồi ghi chỉ số và lập lại hóa đơn");
        }
        BigDecimal previousIndex = readingRepository
                .findFirstByRoomIdAndUtilityTypeAndBillingPeriodLessThanOrderByBillingPeriodDesc(room.getId(), req.utilityType(), period)
                .map(UtilityReading::getCurrentIndex)
                .orElse(req.previousIndex());
        if (previousIndex == null) {
            throw BusinessException.badRequest("Phòng chưa có chỉ số kỳ trước, vui lòng nhập chỉ số cũ");
        }
        if (req.currentIndex().compareTo(previousIndex) < 0) {
            throw BusinessException.badRequest("Chỉ số mới (" + req.currentIndex().stripTrailingZeros().toPlainString()
                    + ") không được nhỏ hơn chỉ số cũ (" + previousIndex.stripTrailingZeros().toPlainString() + ")");
        }
        UtilityReading reading = readingRepository
                .findByRoomIdAndUtilityTypeAndBillingPeriod(room.getId(), req.utilityType(), period)
                .orElse(null);
        if (reading != null && !currentUser.get().isAdmin()) {
            throw BusinessException.forbidden("Phòng " + room.getRoomCode() + " đã có chỉ số kỳ " + period
                    + ". Chỉ quản trị viên mới được sửa chỉ số đã nhập");
        }
        if (reading == null && currentUser.get().isAdmin()) {
            throw BusinessException.forbidden("Quản trị viên chỉ điều chỉnh chỉ số đã nhập; ghi chỉ số mới do nhân viên thực hiện");
        }
        if (reading == null) {
            reading = new UtilityReading();
            reading.setRoom(room);
            reading.setUtilityType(req.utilityType());
            reading.setBillingPeriod(period);
        }
        reading.setPreviousIndex(previousIndex);
        reading.setCurrentIndex(req.currentIndex());
        reading.setUnitPrice(req.unitPrice());
        reading.setRecordedBy(currentUser.accountRef());
        reading.setCreatedAt(LocalDateTime.now(clock));
        return toResponse(readingRepository.save(reading));
    }

    private ReadingResponse toResponse(UtilityReading r) {
        return new ReadingResponse(r.getId(), r.getRoom().getId(), r.getRoom().getRoomCode(), r.getUtilityType(),
                r.getBillingPeriod(), r.getPreviousIndex(), r.getCurrentIndex(), r.consumption(), r.getUnitPrice(),
                r.totalAmount(), r.getCreatedAt());
    }
}
