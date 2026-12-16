package vn.edu.ktx.dms.security;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.edu.ktx.dms.common.BusinessException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class ForgotPasswordGuard {

    private static final int MAX_PER_IP = 20;
    private static final Duration WINDOW = Duration.ofMinutes(10);

    private record Window(Instant start, int count) {
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    public void checkAllowed(String ip) {
        Instant now = clock.instant();
        windows.values().removeIf(w -> !now.isBefore(w.start().plus(WINDOW)));
        Window current = windows.merge(ip, new Window(now, 1), (old, first) -> new Window(old.start(), old.count() + 1));
        if (current.count() > MAX_PER_IP) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "Bạn đã gửi quá nhiều yêu cầu, vui lòng thử lại sau ít phút");
        }
    }
}
