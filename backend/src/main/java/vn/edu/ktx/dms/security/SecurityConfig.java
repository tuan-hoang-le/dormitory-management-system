package vn.edu.ktx.dms.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import vn.edu.ktx.dms.domain.AccountStatus;
import vn.edu.ktx.dms.repository.AccountRepository;

import java.nio.charset.StandardCharsets;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    public static final String SESSION_AUTH_MARKER = "KTX_AUTH_SESSION";
    private static final String STUDENT = "STUDENT";
    private static final String STAFF = "STAFF";
    private static final String ADMIN = "ADMIN";

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository contextRepository,
                                                   AccountRepository accountRepository) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .securityContext(ctx -> ctx.securityContextRepository(contextRepository))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/login").permitAll()
                        .requestMatchers("/api/accounts/**").hasRole(ADMIN)
                        .requestMatchers("/api/students/me").hasRole(STUDENT)
                        .requestMatchers(HttpMethod.POST, "/api/students/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/api/students/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/api/students/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.GET, "/api/students", "/api/students/residents").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/rooms/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/api/rooms/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/api/rooms/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/registrations", "/api/registrations/*/cancel").hasRole(STUDENT)
                        .requestMatchers(HttpMethod.POST, "/api/registrations/*/approve", "/api/registrations/*/reject").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/assignments/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers("/api/reports/**", "/api/utility-readings/**", "/api/fees/**",
                                "/api/lookups/students", "/api/lookups/rooms", "/api/lookups/staff").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/invoices/*/claim-transfer").hasRole(STUDENT)
                        .requestMatchers(HttpMethod.POST, "/api/contracts/**", "/api/invoices/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/api/contracts/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/api/invoices/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/maintenance-requests", "/api/maintenance-requests/*/cancel").hasRole(STUDENT)
                        .requestMatchers(HttpMethod.POST, "/api/maintenance-requests/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers("/api/lookups/my-residence").hasRole(STUDENT)
                        .requestMatchers("/api/approvals/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> writeJson(res, HttpServletResponse.SC_UNAUTHORIZED, "Bạn cần đăng nhập"))
                        .accessDeniedHandler((req, res, e) -> writeJson(res, HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền thực hiện thao tác này")))
                .addFilterBefore(sessionAccountGuard(accountRepository), AuthorizationFilter.class)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable);
        return http.build();
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AccountUserDetailsService userDetailsService, PasswordEncoder encoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(encoder);
        return new ProviderManager(provider);
    }

    /**
     * Kiểm tra phiên mỗi request:
     * 1) Nếu tab hiển thị tài khoản A (header X-Account-Id) nhưng phiên đã đổi sang B ở tab khác -> 401.
     * 2) Đọc lại tài khoản từ DB để chắc chắn tài khoản chưa bị khóa hoặc đổi vai trò giữa phiên.
     */
    private static OncePerRequestFilter sessionAccountGuard(AccountRepository accountRepository) {
        return new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(jakarta.servlet.http.HttpServletRequest req, HttpServletResponse res,
                                            jakarta.servlet.FilterChain chain) throws jakarta.servlet.ServletException, java.io.IOException {
                String path = req.getRequestURI();
                if ("/api/auth/login".equals(path) || "/api/auth/register".equals(path) || "/api/auth/logout".equals(path)) {
                    chain.doFilter(req, res);
                    return;
                }
                String expected = req.getHeader("X-Account-Id");
                var auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.getPrincipal() instanceof AccountPrincipal principal) {
                    if (expected != null && !expected.isBlank()
                            && !expected.equals(String.valueOf(principal.accountId()))) {
                        writeJson(res, HttpServletResponse.SC_UNAUTHORIZED,
                                "Phiên đăng nhập đã chuyển sang tài khoản khác ở tab khác, vui lòng đăng nhập lại");
                        return;
                    }
                    var opt = accountRepository.findById(principal.accountId());
                    if (opt.isPresent()) {
                        var acc = opt.get();
                        if (acc.getStatus() != AccountStatus.ACTIVE || acc.getRole() != principal.role()) {
                            var session = req.getSession(false);
                            if (session != null) session.invalidate();
                            SecurityContextHolder.clearContext();
                            writeJson(res, HttpServletResponse.SC_UNAUTHORIZED,
                                    "Tài khoản đã bị khóa hoặc thay đổi quyền, vui lòng đăng nhập lại");
                            return;
                        }
                    } else {
                        var session = req.getSession(false);
                        if (session != null && Boolean.TRUE.equals(session.getAttribute(SESSION_AUTH_MARKER))) {
                            session.invalidate();
                            SecurityContextHolder.clearContext();
                            writeJson(res, HttpServletResponse.SC_UNAUTHORIZED,
                                    "Tài khoản không còn tồn tại, vui lòng đăng nhập lại");
                            return;
                        }
                    }
                }
                chain.doFilter(req, res);
            }
        };
    }

    private static void writeJson(HttpServletResponse res, int status, String message) throws java.io.IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        res.getWriter().write("{\"status\":" + status + ",\"message\":\"" + message + "\"}");
    }
}
