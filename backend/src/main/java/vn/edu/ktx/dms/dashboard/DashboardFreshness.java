package vn.edu.ktx.dms.dashboard;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Số liệu tổng quan được lưu đệm ngắn hạn để chịu tải; mỗi khi có thao tác ghi thành công
 * (gửi đăng ký, duyệt, thu tiền...) bộ đệm bị xóa ngay để trang Tổng quan luôn phản ánh dữ liệu thật.
 */
@Configuration
@RequiredArgsConstructor
public class DashboardFreshness implements WebMvcConfigurer, HandlerInterceptor {

    private final DashboardService dashboardService;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/**");
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        String m = request.getMethod();
        if (ex == null && response.getStatus() < 400
                && !("GET".equals(m) || "HEAD".equals(m) || "OPTIONS".equals(m))
                && !request.getRequestURI().startsWith("/api/notifications")) {
            dashboardService.evictCache();
        }
    }
}
