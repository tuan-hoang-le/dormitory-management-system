package vn.edu.ktx.dms.student;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.domain.StudentStatus;
import vn.edu.ktx.dms.student.StudentDtos.*;

import java.util.List;

@RestController
@RequestMapping("/api/students")
@RequiredArgsConstructor
public class StudentController {

    private final StudentService studentService;

    @GetMapping
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public List<StudentResponse> list(@RequestParam(required = false) String q,
                                      @RequestParam(required = false) String faculty,
                                      @RequestParam(required = false) String className,
                                      @RequestParam(required = false) StudentStatus status,
                                      @RequestParam(required = false) Boolean residing,
                                      @RequestParam(required = false) Long roomId) {
        return studentService.list(q, faculty, className, status, residing, roomId);
    }

    /** Danh sách phân đoạn cho bảng tải dần. */
    @GetMapping("/page")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public vn.edu.ktx.dms.common.PageResult<StudentResponse> page(@RequestParam(required = false) String q,
                                                                  @RequestParam(required = false) StudentStatus status,
                                                                  @RequestParam(required = false) Boolean residing,
                                                                  @RequestParam(required = false) String building,
                                                                  @RequestParam(defaultValue = "0") int offset,
                                                                  @RequestParam(defaultValue = "40") int limit) {
        return studentService.page(q, status, residing, building, offset, limit);
    }

    @GetMapping("/residents")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public List<StudentResponse> residents(@RequestParam(required = false) String q,
                                           @RequestParam(required = false) Long roomId,
                                           @RequestParam(required = false) String faculty,
                                           @RequestParam(required = false) String className) {
        return studentService.listResidents(q, roomId, faculty, className);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('STUDENT')")
    public StudentResponse me() {
        return studentService.me();
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('STUDENT')")
    public StudentResponse updateMe(@Valid @RequestBody SelfUpdateRequest req) {
        return studentService.updateMe(req);
    }

    @GetMapping("/{id}")
    public StudentResponse detail(@PathVariable Long id) {
        return studentService.detail(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public StudentResponse create(@Valid @RequestBody CreateRequest req) {
        return studentService.create(req);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public StudentResponse update(@PathVariable Long id, @Valid @RequestBody UpdateRequest req) {
        return studentService.update(id, req);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public DeleteResult delete(@PathVariable Long id) {
        return studentService.delete(id);
    }
}
