package vn.edu.ktx.dms.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.edu.ktx.dms.domain.AccountRole;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Tách vai trò: <b>nhân viên thao tác, quản trị viên giám sát</b>.
 * Quản trị viên chỉ được XEM các nghiệp vụ hằng ngày; mọi thao tác ghi vào các nghiệp vụ đó bị từ chối,
 * trừ các việc giám sát / điều chỉnh dành riêng cho quản trị viên:
 * <ul>
 *     <li>giao việc / đổi người phụ trách sự cố;</li>
 *     <li>điều chỉnh tiền phòng của hợp đồng đang hiệu lực;</li>
 *     <li>sửa chỉ số điện nước đã nhập; xóa khoản phí khỏi hóa đơn.</li>
 * </ul>
 * Phê duyệt đề xuất, tài khoản, nhân viên, bảng giá không thuộc nhóm nghiệp vụ nên không bị chặn ở đây.
 * Bộ lọc này chỉ <i>từ chối thêm</i>, không cấp quyền: các kiểm tra vai trò khác vẫn áp dụng.
 */
public class AdminSupervisionGuard extends OncePerRequestFilter {

    private static final List<String> OPERATIONS = List.of(
            "/api/students", "/api/rooms", "/api/registrations", "/api/assignments", "/api/contracts", "/api/contract-requests",
            "/api/invoices", "/api/utility-readings", "/api/fees", "/api/maintenance-requests", "/api/equipment", "/api/violations",
            "/api/priority-requests");

    private static final List<Pattern> ADMIN_ALLOWED = List.of(
            Pattern.compile("POST /api/maintenance-requests/\\d+/(accept|reassign)"),
            Pattern.compile("PUT /api/contracts/\\d+"),
            Pattern.compile("POST /api/utility-readings"),
            Pattern.compile("DELETE /api/invoices/\\d+/items/\\d+"));

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws ServletException, IOException {
        if (isBlocked(req)) {
            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
            res.setContentType("application/json;charset=UTF-8");
            res.getOutputStream().write(("{\"status\":403,\"message\":\"Quản trị viên chỉ giám sát nghiệp vụ này; "
                    + "thao tác do nhân viên thực hiện (quản trị viên duyệt đề xuất, giao việc, điều chỉnh)\"}").getBytes(StandardCharsets.UTF_8));
            return;
        }
        chain.doFilter(req, res);
    }

    private static boolean isBlocked(HttpServletRequest req) {
        String method = req.getMethod();
        if ("GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method)) return false;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AccountPrincipal p) || p.role() != AccountRole.ADMIN) return false;
        String path = req.getRequestURI().substring(req.getContextPath().length());
        if (OPERATIONS.stream().noneMatch(op -> path.equals(op) || path.startsWith(op + "/"))) return false;
        String call = method + " " + path;
        return ADMIN_ALLOWED.stream().noneMatch(p2 -> p2.matcher(call).matches());
    }
}
