package com.stackrivet.app.audit;

import com.stackrivet.audit.aspect.OperationLogAspect;
import com.stackrivet.audit.entity.OperationLogEntity;
import com.stackrivet.audit.service.OperationLogService;
import com.stackrivet.security.jwt.JwtAuthFilter.JwtPrincipal;
import com.stackrivet.security.userdetails.SrUserDetails;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * End-to-end regression guard for the audit {@code user_id=NULL} P0
 * (reviews/2026-05-29-followup-review.md §3.1).
 *
 * <p>This test lives in {@code stackrivet-app} on purpose: it is the only module
 * that can place BOTH the real security principals ({@code JwtPrincipal} /
 * {@code SrUserDetails}) AND the audit {@code OperationLogAspect} on one
 * classpath. {@code stackrivet-audit} must not depend on {@code stackrivet-security}
 * (ArchUnit-enforced), so the audit-module unit test ({@code PrincipalIdResolverTest})
 * can only use a stub principal. Here we drive the <em>real</em> {@code JwtPrincipal}
 * through the <em>real</em> aspect and assert the captured operation-log row carries
 * a non-null {@code user_id} — the exact row that was {@code NULL} before the fix.
 *
 * <p>Pre-fix, both assertions below would fail (the JWT record's accessor is
 * {@code userId()}, the resolver looked for {@code getId()} → NULL).
 */
@DisplayName("Audit operation-log captures the JWT-authenticated caller's user_id")
class AuditUserIdResolutionTest {

    /** Stand-in controller whose method supplies a real join-point signature. */
    static final class SampleController {
        public void createUser() { /* no-op: only its Method/signature is used */ }
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("real JwtPrincipal → operation-log row user_id is non-null (was NULL pre-fix)")
    void operationLogRow_capturesJwtPrincipalUserId() throws Throwable {
        OperationLogEntity row = captureRowAuthenticatedAs(
                new UsernamePasswordAuthenticationToken(
                        new JwtPrincipal("U000000001", "admin"), "[PROTECTED]",
                        AuthorityUtils.createAuthorityList("system:user:create")));

        assertThat(row.getUserId())
                .as("the audit row must carry the JWT caller's snowflake id, not NULL")
                .isEqualTo("U000000001");
        assertThat(row.getUsername()).isEqualTo("admin");
    }

    @Test
    @DisplayName("real SrUserDetails (login principal) → operation-log row user_id is non-null")
    void operationLogRow_capturesSrUserDetailsUserId() throws Throwable {
        OperationLogEntity row = captureRowAuthenticatedAs(
                new UsernamePasswordAuthenticationToken(
                        new SrUserDetails("U000000009", "ops", "{noop}x", true,
                                AuthorityUtils.createAuthorityList("system:user:create")),
                        "[PROTECTED]", AuthorityUtils.createAuthorityList("system:user:create")));

        assertThat(row.getUserId())
                .as("the login-time SrUserDetails principal must also resolve to its id")
                .isEqualTo("U000000009");
    }

    /**
     * Sets {@code auth} + a mock servlet request into the holders, drives
     * {@link OperationLogAspect#aroundController} with a stub join point, and
     * returns the {@link OperationLogEntity} the aspect handed to the writer.
     */
    private OperationLogEntity captureRowAuthenticatedAs(UsernamePasswordAuthenticationToken auth) throws Throwable {
        SecurityContextHolder.getContext().setAuthentication(auth);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/users");
        request.setRemoteAddr("127.0.0.1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        OperationLogService service = mock(OperationLogService.class);
        OperationLogAspect aspect = new OperationLogAspect(service);

        Method method = SampleController.class.getMethod("createUser");
        MethodSignature signature = mock(MethodSignature.class);
        when(signature.getMethod()).thenReturn(method);
        ProceedingJoinPoint pjp = mock(ProceedingJoinPoint.class);
        when(pjp.getSignature()).thenReturn(signature);
        when(pjp.getArgs()).thenReturn(new Object[0]);
        when(pjp.proceed()).thenReturn("ok");

        aspect.aroundController(pjp);

        ArgumentCaptor<OperationLogEntity> captor = ArgumentCaptor.forClass(OperationLogEntity.class);
        verify(service).record(captor.capture());
        return captor.getValue();
    }
}
