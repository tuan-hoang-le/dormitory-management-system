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

import java.nio.charset.StandardCharsets;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final String STUDENT = "STUDENT";
    private static final String STAFF = "STAFF";
    private static final String ADMIN = "ADMIN";

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository contextRepository,
                                                   AccountRevocations revocations) throws Exception {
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
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/forgot-password").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> writeJson(res, HttpServletResponse.SC_UNAUTHORIZED, "Bạn cần đăng nhập"))
                        .accessDeniedHandler((req, res, e) -> writeJson(res, HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền thực hiện thao tác này")))
                .addFilterBefore(sessionAccountGuard(revocations), AuthorizationFilter.class)
                .addFilterBefore(new AdminSupervisionGuard(), AuthorizationFilter.class)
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
     * Cookie phiên dùng chung cho mọi tab của trình duyệt. Nếu tab này hiển thị tài khoản A
     * (header X-Account-Id) nhưng phiên đã bị tab khác đổi sang tài khoản B, từ chối request
     * để tab A không hiển thị dữ liệu của B.
     */
    private static OncePerRequestFilter sessionAccountGuard(AccountRevocations revocations) {
        return new OncePerRequestFilter() {
            @Override
            protected boolean shouldNotFilter(jakarta.servlet.http.HttpServletRequest req) {
                String path = req.getRequestURI().substring(req.getContextPath().length());
                return path.equals("/api/auth/login") || path.equals("/api/auth/register") || path.equals("/api/auth/forgot-password");
            }

            @Override
            protected void doFilterInternal(jakarta.servlet.http.HttpServletRequest req, HttpServletResponse res,
                                            jakarta.servlet.FilterChain chain) throws jakarta.servlet.ServletException, java.io.IOException {
                String expected = req.getHeader("X-Account-Id");
                var auth = SecurityContextHolder.getContext().getAuthentication();
                if (expected != null && !expected.isBlank() && auth != null
                        && auth.getPrincipal() instanceof AccountPrincipal principal
                        && !expected.equals(String.valueOf(principal.accountId()))) {
                    writeJson(res, HttpServletResponse.SC_UNAUTHORIZED,
                            "Phiên đăng nhập đã chuyển sang tài khoản khác ở tab khác, vui lòng đăng nhập lại");
                    return;
                }
                // Tài khoản vừa bị khóa / đặt lại mật khẩu / đổi vai trò: hủy phiên cũ
                var session = req.getSession(false);
                if (session != null && auth != null && auth.getPrincipal() instanceof AccountPrincipal p
                        && revocations.isRevoked(p.accountId(), session.getCreationTime())) {
                    session.invalidate();
                    SecurityContextHolder.clearContext();
                    writeJson(res, HttpServletResponse.SC_UNAUTHORIZED,
                            "Tài khoản của bạn vừa được quản trị viên thay đổi (khóa, đặt lại mật khẩu hoặc đổi vai trò), vui lòng đăng nhập lại");
                    return;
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
