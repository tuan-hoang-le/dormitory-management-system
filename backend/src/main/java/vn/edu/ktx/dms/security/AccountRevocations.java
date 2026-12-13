package vn.edu.ktx.dms.security;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thu hồi phiên đăng nhập của một tài khoản khi quản trị viên khóa, đặt lại mật khẩu hoặc đổi vai trò:
 * mọi phiên tạo trước thời điểm thu hồi bị từ chối ở request kế tiếp, người dùng phải đăng nhập lại
 * (tài khoản bị khóa thì không đăng nhập lại được). Phiên nằm trong bộ nhớ nên danh sách này cũng vậy.
 */
@Component
public class AccountRevocations {

    private final Map<Long, Long> revokedAt = new ConcurrentHashMap<>();

    public void revoke(Long accountId) {
        revokedAt.put(accountId, System.currentTimeMillis());
    }

    /** sessionCreatedAt: thời điểm tạo phiên (mỗi lần đăng nhập tạo phiên mới). */
    public boolean isRevoked(Long accountId, long sessionCreatedAt) {
        Long at = revokedAt.get(accountId);
        return at != null && sessionCreatedAt <= at;
    }
}
