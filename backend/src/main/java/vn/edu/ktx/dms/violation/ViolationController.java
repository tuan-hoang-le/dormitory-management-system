package vn.edu.ktx.dms.violation;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.violation.ViolationService.*;

import java.util.List;

/** Quản lý vi phạm: nhân viên ghi nhận / xử lý, sinh viên tra cứu của mình, quản trị viên theo dõi. */
@RestController
@RequestMapping("/api/violations")
@RequiredArgsConstructor
public class ViolationController {

    private final ViolationService service;

    @GetMapping
    public List<ViolationResponse> list(@RequestParam(required = false) String status, @RequestParam(required = false) String q) {
        return service.list(status, q);
    }

    /** Đoạn danh sách vi phạm cho bảng tải dần. */
    @GetMapping("/page")
    public vn.edu.ktx.dms.common.PageResult<ViolationResponse> page(@RequestParam(required = false) String status,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(defaultValue = "0") int offset,
                                        @RequestParam(defaultValue = "40") int limit) {
        return vn.edu.ktx.dms.common.PageResult.byStatus(service.list(null, q), ViolationResponse::status, status, offset, limit, null);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('STAFF')")
    public ViolationResponse create(@Valid @RequestBody ViolationRequest body) {
        return service.create(body);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('STAFF')")
    public ViolationResponse update(@PathVariable Long id, @Valid @RequestBody ViolationRequest body) {
        return service.update(id, body);
    }

    @PostMapping("/{id}/resolve")
    @PreAuthorize("hasRole('STAFF')")
    public ViolationResponse resolve(@PathVariable Long id, @Valid @RequestBody(required = false) ResolveRequest body) {
        return service.resolve(id, body);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('STAFF')")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
