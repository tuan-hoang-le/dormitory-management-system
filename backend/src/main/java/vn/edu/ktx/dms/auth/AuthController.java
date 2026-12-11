package vn.edu.ktx.dms.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.repository.AccountRepository;
import vn.edu.ktx.dms.security.AccountPrincipal;
import vn.edu.ktx.dms.security.CurrentUser;

import java.time.Clock;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final AccountRepository accountRepository;
    private final CurrentUser currentUser;
    private final Clock clock;

    public record LoginRequest(@NotBlank(message = "Vui lòng nhập tên đăng nhập") String username,
                               @NotBlank(message = "Vui lòng nhập mật khẩu") String password) {
    }

    public record UserInfo(Long accountId, String username, String fullName, String role, Long studentId) {

        static UserInfo of(AccountPrincipal p) {
            return new UserInfo(p.accountId(), p.username(), p.fullName(), p.role().name(), p.studentId());
        }
    }

    @PostMapping("/login")
    @Transactional
    public UserInfo login(@Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(body.username().trim(), body.password()));
        } catch (LockedException ex) {
            throw BusinessException.forbidden("Tài khoản đã bị khóa");
        } catch (BadCredentialsException ex) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Sai tên đăng nhập hoặc mật khẩu");
        }
        HttpSession old = request.getSession(false);
        if (old != null) old.invalidate();
        request.getSession(true);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        AccountPrincipal principal = (AccountPrincipal) authentication.getPrincipal();
        accountRepository.findById(principal.accountId()).ifPresent(a -> a.setLastLoginAt(LocalDateTime.now(clock)));
        return UserInfo.of(principal);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
        SecurityContextHolder.clearContext();
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public UserInfo me() {
        return UserInfo.of(currentUser.get());
    }
}
