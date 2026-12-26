package in.hisab.auth;

import in.hisab.business.AuthUser;
import in.hisab.shared.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
class AuthController {
    record Login(@NotBlank @Pattern(regexp = "\\d{10}") String phone,
                 @NotBlank @Size(max = 72) String password) {
    }

    record Register(@NotBlank @Pattern(regexp = "\\d{10}") String phone,
                    @NotBlank @Size(min = 8, max = 72) String password,
                    @NotBlank @Size(max = 80) String name,
                    @NotBlank @Size(max = 120) String businessName,
                    @NotBlank @Size(max = 100) String inviteCode) {
    }

    record ChangePassword(@NotBlank @Size(max = 72) String currentPassword,
                          @NotBlank @Size(min = 8, max = 72) String newPassword) {
    }

    record Me(String name, String businessName) {
        static Me of(AuthUser user) {
            return new Me(user.name(), user.businessName());
        }
    }

    private final AuthService service;
    private final RateLimiter limiter;
    private final HttpSessionSecurityContextRepository sessions =
            new HttpSessionSecurityContextRepository();

    AuthController(AuthService service, RateLimiter limiter) {
        this.service = service;
        this.limiter = limiter;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    Me register(@Valid @RequestBody Register body, HttpServletRequest request,
                HttpServletResponse response) {
        limiter.check("register:" + request.getRemoteAddr(), 10, Duration.ofHours(1));
        return signIn(service.register(body.phone(), body.password(), body.name(),
                body.businessName(), body.inviteCode()), request, response);
    }

    @PostMapping("/login")
    Me login(@Valid @RequestBody Login body, HttpServletRequest request,
             HttpServletResponse response) {
        Duration window = Duration.ofMinutes(15);
        limiter.check("login-ip:" + request.getRemoteAddr(), 30, window);
        limiter.check("login-phone:" + body.phone(), 10, window);
        return signIn(service.login(body.phone(), body.password()), request, response);
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@AuthenticationPrincipal AuthUser user,
                        @Valid @RequestBody ChangePassword body, HttpServletRequest request) {
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in");
        }
        limiter.check("password:" + user.userId(), 5, Duration.ofMinutes(15));
        service.changePassword(user.userId(), body.currentPassword(), body.newPassword());
        request.changeSessionId();
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }

    @GetMapping("/me")
    Me me(@AuthenticationPrincipal AuthUser user) {
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in");
        }
        return Me.of(user);
    }

    private Me signIn(AuthUser user, HttpServletRequest request, HttpServletResponse response) {
        request.getSession(true);
        // A new session id, so an id planted before sign-in is useless
        request.changeSessionId();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
        SecurityContextHolder.setContext(context);
        sessions.saveContext(context, request, response);
        return Me.of(user);
    }
}
