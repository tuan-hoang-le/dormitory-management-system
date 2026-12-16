package vn.edu.ktx.dms.security;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.edu.ktx.dms.common.BusinessException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Chống dò mật khẩu: sai {@value #MAX_FAILURES} lần liên tiếp với cùng tên đăng nhập (hoặc cùng IP)
 * thì tạm khóa đăng nhập trong 5 phút. Lưu trong bộ nhớ, đủ cho một máy chủ.
 */
@Component
public class LoginAttemptGuard {

    static final int MAX_FAILURES = 5;
    private static final int MAX_FAILURES_PER_IP = 30;
    private static final Duration LOCK = Duration.ofMinutes(5);

    private record Entry(int failures, Instant lockedUntil) {
    }

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttemptGuard(Clock clock) {
        this.clock = clock;
    }

    public void checkAllowed(String username, String ip) {
        Instant now = clock.instant();
        for (String key : keys(username, ip)) {
            Entry e = entries.get(key);
            if (e != null && e.lockedUntil() != null && now.isBefore(e.lockedUntil())) {
                long minutes = Math.max(1, Duration.between(now, e.lockedUntil()).toMinutes() + 1);
                throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS,
                        "Đăng nhập sai quá nhiều lần, vui lòng thử lại sau " + minutes + " phút");
            }
        }
    }

    public void onFailure(String username, String ip) {
        Instant now = clock.instant();
        String[] keys = keys(username, ip);
        bump(keys[0], MAX_FAILURES, now);
        bump(keys[1], MAX_FAILURES_PER_IP, now);
        if (entries.size() > 100_000) entries.clear();
    }

    public void onSuccess(String username, String ip) {
        entries.remove(keys(username, ip)[0]);
    }

    public void unlock(String username) {
        entries.remove(keys(username, null)[0]);
    }

    private void bump(String key, int limit, Instant now) {
        entries.compute(key, (k, e) -> {
            int failures = (e == null || (e.lockedUntil() != null && !now.isBefore(e.lockedUntil()))) ? 1 : e.failures() + 1;
            return new Entry(failures, failures >= limit ? now.plus(LOCK) : null);
        });
    }

    private static String[] keys(String username, String ip) {
        return new String[]{"u:" + (username == null ? "" : username.trim().toLowerCase(Locale.ROOT)), "ip:" + ip};
    }
}
