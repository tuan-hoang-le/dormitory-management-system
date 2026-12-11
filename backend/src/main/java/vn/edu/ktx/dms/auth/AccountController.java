package vn.edu.ktx.dms.auth;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.auth.AccountDtos.*;
import vn.edu.ktx.dms.domain.AccountRole;
import vn.edu.ktx.dms.domain.AccountStatus;

import java.util.List;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AccountController {

    private final AccountService accountService;

    @GetMapping
    public List<AccountResponse> list(@RequestParam(required = false) AccountRole role,
                                      @RequestParam(required = false) AccountStatus status,
                                      @RequestParam(required = false) String q) {
        return accountService.list(role, status, q);
    }

    @GetMapping("/{id}")
    public AccountResponse get(@PathVariable Long id) {
        return accountService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse create(@Valid @RequestBody CreateRequest req) {
        return accountService.create(req);
    }

    @PutMapping("/{id}")
    public AccountResponse update(@PathVariable Long id, @Valid @RequestBody UpdateRequest req) {
        return accountService.update(id, req);
    }

    @PostMapping("/{id}/status")
    public AccountResponse changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        return accountService.changeStatus(id, req.status());
    }

    @PostMapping("/{id}/role")
    public AccountResponse changeRole(@PathVariable Long id, @Valid @RequestBody RoleRequest req) {
        return accountService.changeRole(id, req.role());
    }

    @DeleteMapping("/{id}")
    public DeleteResult delete(@PathVariable Long id) {
        return accountService.delete(id);
    }
}
