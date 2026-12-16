package vn.edu.ktx.dms.lookup;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.ktx.dms.domain.*;
import vn.edu.ktx.dms.repository.AccountRepository;
import vn.edu.ktx.dms.repository.RoomAssignmentRepository;
import vn.edu.ktx.dms.repository.RoomRepository;
import vn.edu.ktx.dms.repository.StudentRepository;
import vn.edu.ktx.dms.room.RoomOccupancyService;
import vn.edu.ktx.dms.security.CurrentUser;
import vn.edu.ktx.dms.security.StaffScope;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/lookups")
@RequiredArgsConstructor
public class LookupController {

    private final StudentRepository studentRepository;
    private final RoomRepository roomRepository;
    private final AccountRepository accountRepository;
    private final RoomAssignmentRepository assignmentRepository;
    private final RoomOccupancyService occupancyService;
    private final CurrentUser currentUser;
    private final StaffScope staffScope;

    public record StudentOption(Long id, String studentCode, String fullName, String status, Long roomId, String roomCode) {
    }

    public record RoomOption(Long id, String roomCode, String roomType, Integer floorNumber, int capacity, long occupied,
                             RoomStatus status) {
    }

    public record StaffOption(Long id, String fullName, AccountRole role) {
    }

    public record MyResidence(Long studentId, String studentCode, String fullName, Long roomId, String roomCode,
                              LocalDate since) {
    }

    @GetMapping("/students")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    @Transactional(readOnly = true)
    public List<StudentOption> students() {
        Map<Long, RoomAssignment> active = assignmentRepository.findAllActive().stream()
                .collect(Collectors.toMap(a -> a.getStudent().getId(), a -> a, (a, b) -> a));
        java.util.Set<String> scope = staffScope.buildings();
        Map<Long, String> buildingByStudent = scope == null ? Map.of() : staffScope.buildingByStudent();
        return studentRepository.findAll().stream()
                .filter(s -> StaffScope.allowsStudent(scope, buildingByStudent, s.getId()))
                .sorted(Comparator.comparing(Student::getStudentCode))
                .map(s -> {
                    RoomAssignment a = active.get(s.getId());
                    return new StudentOption(s.getId(), s.getStudentCode(), s.getFullName(), s.getStatus().name(),
                            a == null ? null : a.getRoom().getId(), a == null ? null : a.getRoom().getRoomCode());
                })
                .toList();
    }

    @GetMapping("/rooms")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    @Transactional(readOnly = true)
    public List<RoomOption> rooms() {
        Map<Long, Long> occupancy = occupancyService.activeCountByRoom();
        java.util.Set<String> scope = staffScope.buildings();
        return roomRepository.findAll().stream()
                .filter(r -> StaffScope.allows(scope, r))
                .sorted(Comparator.comparing(Room::getRoomCode))
                .map(r -> new RoomOption(r.getId(), r.getRoomCode(), r.getRoomType(), r.getFloorNumber(), r.getCapacity(),
                        occupancy.getOrDefault(r.getId(), 0L), r.getStatus()))
                .toList();
    }

    @GetMapping("/staff")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public List<StaffOption> staff() {
        return accountRepository.findByRoleInAndStatusOrderByFullName(List.of(AccountRole.STAFF), AccountStatus.ACTIVE)
                .stream().map(a -> new StaffOption(a.getId(), a.getFullName(), a.getRole())).toList();
    }

    @GetMapping("/my-residence")
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional(readOnly = true)
    public MyResidence myResidence() {
        Long studentId = currentUser.requireStudentId();
        Student s = studentRepository.findById(studentId).orElseThrow();
        return assignmentRepository.findByStudentIdAndStatus(studentId, AssignmentStatus.ACTIVE)
                .map(a -> new MyResidence(s.getId(), s.getStudentCode(), s.getFullName(), a.getRoom().getId(),
                        a.getRoom().getRoomCode(), a.getStartDate()))
                .orElse(new MyResidence(s.getId(), s.getStudentCode(), s.getFullName(), null, null, null));
    }
}
