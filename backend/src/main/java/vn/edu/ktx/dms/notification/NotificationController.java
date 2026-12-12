package vn.edu.ktx.dms.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.notification.NotificationService.NotificationList;

import java.util.Map;

/** Thông báo của người đang đăng nhập (mọi vai trò). */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public NotificationList list(@RequestParam(defaultValue = "20") int limit) {
        return notificationService.mine(limit);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount() {
        return Map.of("unread", notificationService.unreadCount());
    }

    @PostMapping("/{id}/read")
    public Map<String, Long> read(@PathVariable Long id) {
        notificationService.markRead(id);
        return Map.of("unread", notificationService.unreadCount());
    }

    @PostMapping("/read-all")
    public Map<String, Long> readAll() {
        notificationService.markAllRead();
        return Map.of("unread", 0L);
    }
}
