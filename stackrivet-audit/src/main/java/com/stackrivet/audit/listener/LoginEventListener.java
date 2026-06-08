package com.stackrivet.audit.listener;

import com.stackrivet.audit.entity.LoginLogEntity;
import com.stackrivet.audit.service.LoginLogService;
import com.stackrivet.audit.support.PrincipalIdResolver;
import com.stackrivet.audit.support.RequestContextSnapshot;
import com.stackrivet.audit.support.SensitiveDataRedactor;
import com.stackrivet.common.web.TraceIdHolder;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Trigger that emits one {@code sr_audit_login_log} row per authentication
 * attempt. Listens for Spring Security's standard
 * {@code AuthenticationSuccessEvent} and {@code AbstractAuthenticationFailureEvent}.
 * <p>
 * The login flow's {@code AuthService} publishes these events explicitly on every
 * success/failure (the app's {@code AuthenticationManager} is a hand-built
 * {@code ProviderManager} that does not auto-publish), so each attempt produces
 * exactly one event here.
 */
@Component
public class LoginEventListener {

    private static final Logger log = LoggerFactory.getLogger(LoginEventListener.class);

    private final LoginLogService loginLogService;

    public LoginEventListener(LoginLogService loginLogService) {
        this.loginLogService = loginLogService;
    }

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent event) {
        try {
            Authentication auth = event.getAuthentication();
            LoginLogEntity row = baseRow(auth);
            row.setSuccess(true);
            loginLogService.record(row);
        } catch (Throwable t) {
            log.debug("audit login log (success) write failed: {}", t.toString());
        }
    }

    @EventListener
    public void onFailure(AbstractAuthenticationFailureEvent event) {
        try {
            Authentication auth = event.getAuthentication();
            LoginLogEntity row = baseRow(auth);
            row.setSuccess(false);
            // redaction: the failure-reason message can include the value
            // the user typed; pipe through the redactor before persistence.
            String reason = event.getException() != null
                    ? event.getException().getClass().getSimpleName()
                    : "Unknown";
            row.setFailureReason(SensitiveDataRedactor.truncate(reason));
            // Failure events carry a UsernamePasswordAuthenticationToken whose
            // principal is the raw username string — not a UserDetails. The base
            // row will have already captured that via auth.getName().
            loginLogService.record(row);
        } catch (Throwable t) {
            log.debug("audit login log (failure) write failed: {}", t.toString());
        }
    }

    private LoginLogEntity baseRow(Authentication auth) {
        HttpServletRequest request = RequestContextSnapshot.currentRequest();
        LoginLogEntity row = new LoginLogEntity();
        row.setTraceId(TraceIdHolder.current());
        row.setUsername(auth != null ? safeUsername(auth) : null);
        row.setUserId(PrincipalIdResolver.userId(auth));
        row.setIp(RequestContextSnapshot.clientIp(request));
        row.setUserAgent(SensitiveDataRedactor.truncate(RequestContextSnapshot.userAgent(request)));
        return row;
    }

    private static String safeUsername(Authentication auth) {
        String n = auth.getName();
        return n == null || n.isBlank() ? null : n;
    }
}
