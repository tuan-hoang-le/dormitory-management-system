package vn.edu.ktx.dms.priority;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.ktx.dms.domain.PriorityGroup;
import vn.edu.ktx.dms.priority.PriorityDiscountService.DiscountRequest;
import vn.edu.ktx.dms.priority.PriorityDiscountService.DiscountResponse;
import vn.edu.ktx.dms.priority.PriorityRequestService.HandleRequest;
import vn.edu.ktx.dms.priority.PriorityRequestService.PriorityRequestResponse;
import vn.edu.ktx.dms.priority.PriorityRequestService.ProofFile;
import vn.edu.ktx.dms.priority.PriorityRequestService.Status;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PriorityController {

    private final PriorityRequestService requests;
    private final PriorityDiscountService discounts;

    @GetMapping("/priority-discounts")
    public List<DiscountResponse> discounts() {
        return discounts.list();
    }

    @PutMapping("/priority-discounts/{group}")
    @PreAuthorize("hasRole('ADMIN')")
    public DiscountResponse saveDiscount(@PathVariable PriorityGroup group, @Valid @RequestBody DiscountRequest body) {
        return discounts.save(group, body.percent());
    }

    @GetMapping("/priority-requests")
    public List<PriorityRequestResponse> list(@RequestParam(required = false) Status status,
                                              @RequestParam(required = false) Long studentId) {
        return requests.list(status, studentId);
    }

    @PostMapping(value = "/priority-requests", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('STUDENT')")
    public PriorityRequestResponse create(@RequestParam(required = false) PriorityGroup priorityGroup,
                                          @RequestParam(required = false) String note,
                                          @RequestParam(required = false) MultipartFile file) {
        return requests.create(priorityGroup, note, file);
    }

    @GetMapping("/priority-requests/{id}/file")
    public ResponseEntity<Resource> file(@PathVariable Long id) {
        ProofFile proof = requests.proof(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(proof.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(proof.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(proof.resource());
    }

    @PostMapping("/priority-requests/{id}/approve")
    @PreAuthorize("hasRole('STAFF')")
    public PriorityRequestResponse approve(@PathVariable Long id, @Valid @RequestBody(required = false) HandleRequest body) {
        return requests.approve(id, body);
    }

    @PostMapping("/priority-requests/{id}/reject")
    @PreAuthorize("hasRole('STAFF')")
    public PriorityRequestResponse reject(@PathVariable Long id, @Valid @RequestBody HandleRequest body) {
        return requests.reject(id, body);
    }

    @DeleteMapping("/priority-requests/{id}")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Void> withdraw(@PathVariable Long id) {
        requests.withdraw(id);
        return ResponseEntity.noContent().build();
    }
}
