package vn.edu.ktx.dms.maintenance;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.domain.RequestCategory;
import vn.edu.ktx.dms.domain.RequestStatus;
import vn.edu.ktx.dms.maintenance.MaintenanceDtos.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/maintenance-requests")
@RequiredArgsConstructor
public class MaintenanceController {

    private final MaintenanceService maintenanceService;

    @GetMapping
    public List<RequestResponse> list(@RequestParam(required = false) RequestStatus status,
                                      @RequestParam(required = false) RequestCategory category,
                                      @RequestParam(required = false) String q,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                      @RequestParam(defaultValue = "false") boolean mine) {
        return maintenanceService.list(status, category, q, from, to, mine);
    }

    /** Đoạn danh sách yêu cầu sửa chữa cho bảng tải dần (giữ thứ tự sắp xếp phía máy chủ). */
    @GetMapping("/page")
    public vn.edu.ktx.dms.common.PageResult<RequestResponse> page(@RequestParam(required = false) RequestStatus status,
                                      @RequestParam(required = false) RequestCategory category,
                                      @RequestParam(required = false) String q,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                      @RequestParam(defaultValue = "false") boolean mine,
                                      @RequestParam(defaultValue = "newest") String sort,
                                      @RequestParam(defaultValue = "0") int offset,
                                      @RequestParam(defaultValue = "40") int limit) {
        var all = new java.util.ArrayList<>(maintenanceService.list(null, category, q, from, to, mine));
        java.util.Comparator<RequestResponse> byDate = java.util.Comparator.comparing(RequestResponse::createdAt,
                java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder()));
        switch (sort) {
            case "oldest" -> all.sort(byDate);
            case "priority" -> all.sort(java.util.Comparator.comparing((RequestResponse r) -> r.priority() == null ? 9 : switch (r.priority().name()) {
                case "URGENT" -> 0; case "HIGH" -> 1; case "MEDIUM" -> 2; default -> 3; }).thenComparing(byDate.reversed()));
            default -> all.sort(byDate.reversed());
        }
        return vn.edu.ktx.dms.common.PageResult.byStatus(all, r -> r.status().name(), status == null ? null : status.name(), offset, limit, null);
    }

    @GetMapping("/{id}")
    public RequestDetail detail(@PathVariable Long id) {
        return maintenanceService.detail(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('STUDENT')")
    public RequestResponse create(@Valid @RequestBody CreateRequest body) {
        return maintenanceService.create(body);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('STUDENT')")
    public RequestResponse cancel(@PathVariable Long id) {
        return maintenanceService.cancel(id);
    }

    @PostMapping("/{id}/accept")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public RequestResponse accept(@PathVariable Long id, @Valid @RequestBody AcceptRequest body) {
        return maintenanceService.accept(id, body);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public RequestResponse reject(@PathVariable Long id, @Valid @RequestBody RejectRequest body) {
        return maintenanceService.reject(id, body);
    }

    @PostMapping("/{id}/progress")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public RequestResponse progress(@PathVariable Long id, @Valid @RequestBody ProgressRequest body) {
        return maintenanceService.progress(id, body);
    }

    @PostMapping("/{id}/resolve")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public RequestResponse resolve(@PathVariable Long id, @Valid @RequestBody ResolveRequest body) {
        return maintenanceService.resolve(id, body);
    }

    @PostMapping("/{id}/reassign")
    @PreAuthorize("hasRole('ADMIN')")
    public RequestResponse reassign(@PathVariable Long id, @Valid @RequestBody ReassignRequest body) {
        return maintenanceService.reassign(id, body);
    }
}
