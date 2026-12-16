package vn.edu.ktx.dms.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.approval.ApprovalService;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.domain.Account;
import vn.edu.ktx.dms.repository.AccountRepository;
import vn.edu.ktx.dms.security.AccountPrincipal;
import vn.edu.ktx.dms.security.CurrentUser;
import vn.edu.ktx.dms.security.ForgotPasswordGuard;
import vn.edu.ktx.dms.security.LoginAttemptGuard;
import vn.edu.ktx.dms.student.StudentDtos;
import vn.edu.ktx.dms.student.StudentService;

import java.time.Clock;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;
    private final StudentService studentService;
    private final LoginAttemptGuard loginGuard;
    private final ForgotPasswordGuard forgotGuard;
    private final ApprovalService approvalService;
    private final vn.edu.ktx.dms.security.StaffScope staffScope;
    private final Clock clock;

    public record LoginRequest(@NotBlank(message = "Vui lòng nhập tên đăng nhập") String username,
                               @NotBlank(message = "Vui lòng nhập mật khẩu") String password) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "Vui lòng nhập mật khẩu hiện tại") String currentPassword,
            @NotBlank(message = "Vui lòng nhập mật khẩu mới")
            @Size(min = 6, max = 100, message = "Mật khẩu mới phải từ 6 đến 100 ký tự") String newPassword) {
    }

    /** buildings: tòa nhân viên phụ trách; null = không giới hạn (quản trị viên, sinh viên, nhân viên chưa được giao tòa). */
    public record UserInfo(Long accountId, String username, String fullName, String role, Long studentId,
                           java.util.Set<String> buildings) {
    }

    private UserInfo info(AccountPrincipal p) {
        java.util.Set<String> buildings = p.role() == vn.edu.ktx.dms.domain.AccountRole.STAFF ? staffScope.buildingsOf(p.accountId()) : null;
        return new UserInfo(p.accountId(), p.username(), p.fullName(), p.role().name(), p.studentId(), buildings);
    }

    @PostMapping("/login")
    @Transactional
    public UserInfo login(@Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
        return startSession(body.username(), body.password(), request, response);
    }

    /** Sinh viên tự đăng ký tài khoản, sau đó được đăng nhập luôn. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public UserInfo register(@Valid @RequestBody StudentDtos.SignUpRequest body, HttpServletRequest request, HttpServletResponse response) {
        studentService.signUp(body);
        accountRepository.flush();
        return startSession(body.username(), body.password(), request, response);
    }

    public record ForgotPasswordRequest(
            @NotBlank(message = "Vui lòng nhập mã sinh viên")
            @Size(max = 20, message = "Mã sinh viên tối đa 20 ký tự") String studentCode) {
    }

    public record MessageResponse(String message) {
    }

    @PostMapping("/forgot-password")
    public MessageResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest body, HttpServletRequest request) {
        forgotGuard.checkAllowed(request.getRemoteAddr());
        String code = body.studentCode().trim().toUpperCase(java.util.Locale.ROOT);
        approvalService.requestPasswordReset(code);
        return new MessageResponse("Đã ghi nhận yêu cầu cho mã sinh viên " + code
                + ". Nếu mã đúng và đã có tài khoản, quản trị viên sẽ xem xét. Khi được duyệt, bạn đăng nhập bằng mật khẩu mặc định.");
    }

    private UserInfo startSession(String username, String password, HttpServletRequest request, HttpServletResponse response) {
        String ip = request.getRemoteAddr();
        loginGuard.checkAllowed(username, ip);
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username.trim(), password));
        } catch (LockedException ex) {
            throw BusinessException.forbidden("Tài khoản đã bị khóa");
        } catch (BadCredentialsException ex) {
            loginGuard.onFailure(username, ip);
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Sai tên đăng nhập hoặc mật khẩu");
        }
        loginGuard.onSuccess(username, ip);
        HttpSession old = request.getSession(false);
        if (old != null) old.invalidate();
        request.getSession(true);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        AccountPrincipal principal = (AccountPrincipal) authentication.getPrincipal();
        accountRepository.findById(principal.accountId()).ifPresent(a -> a.setLastLoginAt(LocalDateTime.now(clock)));
        return info(principal);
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
        return info(currentUser.get());
    }

    @PostMapping("/change-password")
    @Transactional
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest body) {
        Account account = accountRepository.findById(currentUser.get().accountId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy tài khoản"));
        if (!passwordEncoder.matches(body.currentPassword(), account.getPasswordHash())) {
            throw BusinessException.badRequest("Mật khẩu hiện tại không đúng");
        }
        if (body.currentPassword().equals(body.newPassword())) {
            throw BusinessException.badRequest("Mật khẩu mới phải khác mật khẩu hiện tại");
        }
        account.setPasswordHash(passwordEncoder.encode(body.newPassword()));
        return ResponseEntity.noContent().build();
    }
}
