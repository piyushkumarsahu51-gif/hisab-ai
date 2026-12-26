package in.hisab.shared;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** One line per request. Never logs bodies, so names and sentences stay out of the logs. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE) // also log requests that security rejects
class RequestLogFilter extends OncePerRequestFilter {
    private static final Logger LOG = LoggerFactory.getLogger(RequestLogFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String id = UUID.randomUUID().toString().substring(0, 8);
        long start = System.currentTimeMillis();
        boolean failed = true;
        MDC.put("requestId", id);
        response.setHeader("X-Request-Id", id);
        try {
            chain.doFilter(request, response);
            failed = false;
        } finally {
            int status = failed ? 500 : response.getStatus();
            String line = "{} {} -> {} in {} ms";
            Object[] values = {request.getMethod(), request.getRequestURI(), status,
                    System.currentTimeMillis() - start};
            if (status >= 400) {
                LOG.warn(line, values);
            } else {
                LOG.info(line, values);
            }
            MDC.remove("requestId");
        }
    }
}
