package vn.edu.ktx.dms.report;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.ktx.dms.domain.RoomStatus;
import vn.edu.ktx.dms.report.ReportDtos.*;

import java.util.List;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('STAFF','ADMIN')")
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/students")
    public StudentReport students(@RequestParam(required = false) String faculty,
                                  @RequestParam(required = false) String className) {
        return reportService.students(faculty, className);
    }

    @GetMapping("/rooms")
    public RoomReport rooms(@RequestParam(required = false) Integer floor,
                            @RequestParam(required = false) String roomType,
                            @RequestParam(required = false) RoomStatus status) {
        return reportService.rooms(floor, roomType, status);
    }

    @GetMapping("/available-rooms")
    public List<RoomRow> availableRooms(@RequestParam(required = false) Integer floor,
                                        @RequestParam(required = false) String roomType,
                                        @RequestParam(required = false) Integer minFree) {
        return reportService.availableRooms(floor, roomType, minFree);
    }

    @GetMapping("/finance")
    @PreAuthorize("hasRole('ADMIN')")
    public FinanceReport finance(@RequestParam(required = false) String from,
                                 @RequestParam(required = false) String to) {
        return reportService.finance(from, to);
    }
}
