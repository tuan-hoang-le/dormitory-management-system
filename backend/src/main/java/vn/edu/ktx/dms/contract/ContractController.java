package vn.edu.ktx.dms.contract;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.contract.ContractDtos.*;
import vn.edu.ktx.dms.domain.ContractStatus;

import java.util.List;

@RestController
@RequestMapping("/api/contracts")
@RequiredArgsConstructor
public class ContractController {

    private final ContractService contractService;

    @GetMapping
    public List<ContractResponse> list(@RequestParam(required = false) ContractStatus status,
                                       @RequestParam(required = false) String q,
                                       @RequestParam(defaultValue = "false") boolean expiring) {
        return contractService.list(status, q, expiring);
    }

    @GetMapping("/{id}")
    public ContractDetail detail(@PathVariable Long id) {
        return contractService.detail(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public ContractResponse create(@Valid @RequestBody CreateRequest body) {
        return contractService.create(body);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public ContractResponse update(@PathVariable Long id, @Valid @RequestBody UpdateRequest body) {
        return contractService.update(id, body);
    }

    @PostMapping("/{id}/sign")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public ContractResponse sign(@PathVariable Long id) {
        return contractService.sign(id);
    }

    @PostMapping("/{id}/extend")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public ContractResponse extend(@PathVariable Long id, @Valid @RequestBody ExtendRequest body) {
        return contractService.extend(id, body);
    }

    @PostMapping("/{id}/terminate")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public ContractResponse terminate(@PathVariable Long id, @Valid @RequestBody TerminateRequest body) {
        return contractService.terminate(id, body);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public ContractResponse cancel(@PathVariable Long id, @Valid @RequestBody(required = false) CancelRequest body) {
        return contractService.cancel(id, body);
    }
}
