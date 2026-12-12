package vn.edu.ktx.dms.registration;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.domain.AssignmentStatus;
import vn.edu.ktx.dms.registration.RegistrationDtos.*;

import java.util.List;

@RestController
@RequestMapping("/api/assignments")
@RequiredArgsConstructor
public class RoomAssignmentController {

    private final RoomAssignmentService assignmentService;

    @GetMapping
    public List<AssignmentResponse> list(@RequestParam(required = false) AssignmentStatus status,
                                         @RequestParam(required = false) Long studentId,
                                         @RequestParam(required = false) Long roomId,
                                         @RequestParam(required = false) String q) {
        return assignmentService.list(status, studentId, roomId, q);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public AssignmentResponse assign(@Valid @RequestBody AssignRequest req) {
        return assignmentService.assign(req);
    }

    @PostMapping("/transfer")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public AssignmentResponse transfer(@Valid @RequestBody TransferRequest req) {
        return assignmentService.transfer(req);
    }

    @PostMapping("/checkout")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public AssignmentResponse checkout(@Valid @RequestBody CheckoutRequest req) {
        return assignmentService.checkout(req);
    }
}
