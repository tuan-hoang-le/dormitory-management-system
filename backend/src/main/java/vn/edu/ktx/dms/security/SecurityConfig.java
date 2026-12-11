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
    public SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository contextRepository) throws Exception {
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
                        .requestMatchers(HttpMethod.POST, "/api/contracts/**", "/api/invoices/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/api/contracts/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/api/invoices/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/maintenance-requests", "/api/maintenance-requests/*/cancel").hasRole(STUDENT)
                        .requestMatchers(HttpMethod.POST, "/api/maintenance-requests/**").hasAnyRole(STAFF, ADMIN)
                        .requestMatchers("/api/lookups/my-residence").hasRole(STUDENT)
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> writeJson(res, HttpServletResponse.SC_UNAUTHORIZED, "Bạn cần đăng nhập"))
                        .accessDeniedHandler((req, res, e) -> writeJson(res, HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền thực hiện thao tác này")))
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

    private static void writeJson(HttpServletResponse res, int status, String message) throws java.io.IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        res.getWriter().write("{\"status\":" + status + ",\"message\":\"" + message + "\"}");
    }
}
