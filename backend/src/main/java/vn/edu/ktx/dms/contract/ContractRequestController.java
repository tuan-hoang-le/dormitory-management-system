package vn.edu.ktx.dms.contract;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.contract.ContractRequestService.*;

import java.util.List;

/** Yêu cầu gia hạn / chấm dứt hợp đồng: sinh viên gửi, nhân viên xử lý, chấm dứt cần quản trị viên duyệt. */
@RestController
@RequiredArgsConstructor
public class ContractRequestController {

    private final ContractRequestService service;

    @GetMapping("/api/contract-requests")
    public List<RequestResponse> list() {
        return service.list();
    }

    @PostMapping("/api/contract-requests/contract/{contractId}")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('STUDENT')")
    public RequestResponse create(@PathVariable Long contractId, @Valid @RequestBody CreateRequest body) {
        return service.create(contractId, body);
    }

    @PostMapping("/api/contract-requests/{id}/approve")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public RequestResponse approve(@PathVariable Long id, @Valid @RequestBody(required = false) HandleRequest body) {
        return service.approve(id, body);
    }

    @PostMapping("/api/contract-requests/{id}/reject")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public RequestResponse reject(@PathVariable Long id, @Valid @RequestBody HandleRequest body) {
        return service.reject(id, body);
    }

    @PostMapping("/api/contract-requests/{id}/withdraw")
    @PreAuthorize("hasRole('STUDENT')")
    public void withdraw(@PathVariable Long id) {
        service.withdraw(id);
    }
}
