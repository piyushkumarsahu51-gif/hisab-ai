package in.hisab.shared;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Counts attempts in memory. Enough while the app runs as a single server. */
@Component
public class RateLimiter {
    private record Window(long endsAt, int count) {
    }

    private final Map<String, Window> windows = new HashMap<>();

    public synchronized void check(String key, int limit, Duration period) {
        long now = System.currentTimeMillis();
        if (windows.size() > 10_000) {
            windows.values().removeIf(w -> w.endsAt() <= now);
        }
        Window window = windows.get(key);
        if (window == null || window.endsAt() <= now) {
            window = new Window(now + period.toMillis(), 0);
        }
        if (window.count() >= limit) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many attempts. Try again later.");
        }
        windows.put(key, new Window(window.endsAt(), window.count() + 1));
    }
}
