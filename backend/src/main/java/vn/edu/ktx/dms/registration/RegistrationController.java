package vn.edu.ktx.dms.registration;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.domain.RegistrationStatus;
import vn.edu.ktx.dms.registration.RegistrationDtos.*;

import java.util.List;

@RestController
@RequestMapping("/api/registrations")
@RequiredArgsConstructor
public class RegistrationController {

    private final RegistrationService registrationService;

    @GetMapping
    public List<RegistrationResponse> list(@RequestParam(required = false) RegistrationStatus status,
                                           @RequestParam(required = false) String q) {
        return registrationService.list(status, q);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('STUDENT')")
    public RegistrationResponse create(@Valid @RequestBody(required = false) CreateRegistrationRequest req) {
        return registrationService.create(req);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('STUDENT')")
    public RegistrationResponse cancel(@PathVariable Long id) {
        return registrationService.cancel(id);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public RegistrationResponse approve(@PathVariable Long id,
                                        @Valid @RequestBody(required = false) ApproveRequest req) {
        return registrationService.approve(id, req);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public RegistrationResponse reject(@PathVariable Long id, @Valid @RequestBody RejectRequest req) {
        return registrationService.reject(id, req);
    }
}
