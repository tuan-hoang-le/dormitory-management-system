package vn.edu.ktx.dms.approval;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.approval.ApprovalDtos.*;
import vn.edu.ktx.dms.domain.ApprovalStatus;

import java.util.List;

@RestController
@RequestMapping("/api/approvals")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('STAFF','ADMIN')")
public class ApprovalController {

    private final ApprovalService approvalService;
    private final StudentInboxService studentInboxService;

    @GetMapping("/student-requests")
    public List<StudentInboxService.InboxItem> studentRequests() {
        return studentInboxService.pending();
    }

    @GetMapping
    public List<ApprovalResponse> list(@RequestParam(required = false) ApprovalStatus status) {
        return approvalService.list(status);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApprovalResponse create(@Valid @RequestBody CreateRequest body) {
        return approvalService.create(body);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ApprovalResponse approve(@PathVariable Long id, @Valid @RequestBody(required = false) ReviewRequest body) {
        return approvalService.approve(id, body);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ApprovalResponse reject(@PathVariable Long id, @Valid @RequestBody ReviewRequest body) {
        return approvalService.reject(id, body);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> withdraw(@PathVariable Long id) {
        approvalService.withdraw(id);
        return ResponseEntity.noContent().build();
    }
}
