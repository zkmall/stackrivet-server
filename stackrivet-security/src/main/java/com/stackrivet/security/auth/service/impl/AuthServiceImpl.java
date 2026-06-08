package com.stackrivet.security.auth.service.impl;

import com.stackrivet.common.datascope.DataScope;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.system.MenuRow;
import com.stackrivet.common.system.SystemUserDirectory;
import com.stackrivet.common.system.UserProfile;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.security.auth.AuthService;
import com.stackrivet.security.auth.LoginAttemptService;
import com.stackrivet.security.auth.dto.LoginRequest;
import com.stackrivet.security.auth.dto.LoginResponse;
import com.stackrivet.security.auth.dto.MenuNode;
import com.stackrivet.security.auth.dto.MeResponse;
import com.stackrivet.security.auth.dto.UserInfo;
import com.stackrivet.security.jwt.JwtAuthFilter;
import com.stackrivet.security.jwt.JwtTokenProvider;
import com.stackrivet.security.jwt.RevokedTokenStore;
import com.stackrivet.security.userdetails.SrUserDetails;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Login + /me implementation backed by the AuthenticationManager, with
 * system-owned identity data read through {@link SystemUserDirectory}.
 */
@Service
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider tokenProvider;
    private final SystemUserDirectory users;
    private final RevokedTokenStore revokedTokenStore;
    private final ApplicationEventPublisher events;
    private final LoginAttemptService loginAttempts;

    public AuthServiceImpl(AuthenticationManager authenticationManager,
                           JwtTokenProvider tokenProvider,
                           SystemUserDirectory users,
                           RevokedTokenStore revokedTokenStore,
                           ApplicationEventPublisher events,
                           LoginAttemptService loginAttempts) {
        this.authenticationManager = authenticationManager;
        this.tokenProvider = tokenProvider;
        this.users = users;
        this.revokedTokenStore = revokedTokenStore;
        this.events = events;
        this.loginAttempts = loginAttempts;
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        String username = request.username();
        // Resolve the login tenant: an explicit request.tenant() (multitenant login) or the
        // default tenant (single-tenant behavior, unchanged). Set it on TenantContext BEFORE
        // authentication so SrUserDetailsService scopes the user lookup to the right tenant,
        // and restore the previous value in finally so a pooled worker thread never leaks it.
        String tenant = (request.tenant() == null || request.tenant().isBlank())
                ? JwtTokenProvider.DEFAULT_TENANT
                : request.tenant().trim();
        String previousTenant = TenantContext.get();
        TenantContext.set(tenant);
        // Brute-force counters are keyed per (tenant, username): the same username in two
        // tenants is two distinct accounts and must not lock out or clear each other.
        String attemptKey = tenant + ":" + username;
        try {
            // brute-force guard: reject early when this account is locked out after too many
            // recent failures (the captcha-alternative the requirement explicitly permits).
            if (loginAttempts.isLocked(attemptKey)) {
                throw new BusinessException(ErrorCode.AUTH_LOCKED);
            }
            return doLogin(username, request.password(), attemptKey);
        } finally {
            if (previousTenant != null) {
                TenantContext.set(previousTenant);
            } else {
                TenantContext.clear();
            }
        }
    }

    private LoginResponse doLogin(String username, String password, String attemptKey) {
        UsernamePasswordAuthenticationToken token =
                new UsernamePasswordAuthenticationToken(username, password);
        Authentication auth;
        try {
            auth = authenticationManager.authenticate(token);
        } catch (AuthenticationException ex) {
            loginAttempts.recordFailure(attemptKey);
            // Explicitly publish failure event so the audit module's LoginEventListener
            // records the attempt (Spring's autoconfigured AuthenticationManager doesn't
            // always wire an EventPublisher into ProviderManager — fail-safe here).
            events.publishEvent(new AuthenticationFailureBadCredentialsEvent(token, ex));
            throw ex;
        }
        loginAttempts.recordSuccess(attemptKey);
        // Same fail-safe for success: explicit publish guarantees audit even when the
        // chain didn't auto-publish.
        events.publishEvent(new AuthenticationSuccessEvent(auth));

        SrUserDetails principal = (SrUserDetails) auth.getPrincipal();
        // Stamp the successful-login time so the Users grid's "last login" column is live
        // (the column existed but was never written). Bound params; dialect-neutral.
        users.recordLastLogin(principal.getId(), java.time.LocalDateTime.now());
        List<String> authorities = principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        // Multitenancy spec §1 Scenario 1: the JWT MUST carry the user's tenant id
        // so JwtAuthFilter on subsequent requests can populate TenantContext from
        // a signed claim, not a header.
        String tenantId = loadUserTenantId(principal.getId());
        // data-permission spec: resolve the caller's dept + widest role data_scope at mint
        // time — the data-scope analogue of the tenant_id claim. JwtAuthFilter re-hydrates
        // these into DataScopeContext on every subsequent request.
        String deptId = loadUserDeptId(principal.getId());
        DataScope dataScope = resolveWidestDataScope(principal.getId());
        String accessToken = tokenProvider.issueAccessToken(
                principal.getId(), principal.getUsername(), tenantId,
                deptId, dataScope.code(), authorities);

        UserInfo userInfo = loadUserInfo(principal.getId(), principal.getUsername());
        List<MenuNode> menuTree = loadMenuTree(principal.getId());

        return new LoginResponse(
                accessToken, "Bearer", tokenProvider.getAccessTokenTtlSeconds(),
                userInfo, authorities, menuTree
        );
    }

    @Override
    public void logout(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) return;
        try {
            io.jsonwebtoken.Claims claims = tokenProvider.parse(accessToken);
            String jti = claims.getId();
            java.util.Date exp = claims.getExpiration();
            if (jti == null || exp == null) return;
            long remainingMs = exp.getTime() - System.currentTimeMillis();
            if (remainingMs <= 0) return; // already expired — JwtAuthFilter rejects naturally
            revokedTokenStore.revoke(jti, java.time.Duration.ofMillis(remainingMs));
        } catch (io.jsonwebtoken.JwtException ex) {
            // Malformed / forged / expired — nothing to revoke. Logout is idempotent.
        }
    }

    @Override
    public MeResponse me() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof JwtAuthFilter.JwtPrincipal jp)) {
            throw new IllegalStateException("No authenticated principal in SecurityContext");
        }
        List<String> authorities = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        return new MeResponse(loadUserInfo(jp.userId(), jp.username()), authorities, loadMenuTree(jp.userId()));
    }

    private String loadUserTenantId(String userId) {
        String tenantId = users.findTenantId(userId);
        return (tenantId == null || tenantId.isBlank())
                ? com.stackrivet.security.jwt.JwtTokenProvider.DEFAULT_TENANT
                : tenantId;
    }

    private String loadUserDeptId(String userId) {
        return users.findDeptId(userId);
    }

    /**
     * The widest {@code data_scope} across the user's role grants ({@code all > dept_tree >
     * dept > self}); a user with no roles resolves to {@link DataScope#SELF}. Reads through
     * the {@link SystemUserDirectory} SPI, which is not itself data-scope filtered — login
     * legitimately resolves the just-authenticated user's own attributes.
     */
    private DataScope resolveWidestDataScope(String userId) {
        return DataScope.widest(users.findRoleDataScopeCodes(userId));
    }

    private UserInfo loadUserInfo(String userId, String fallbackUsername) {
        return users.findProfile(userId)
                .map(this::toUserInfo)
                .orElseGet(() -> new UserInfo(userId, fallbackUsername, null, null, null));
    }

    private List<MenuNode> loadMenuTree(String userId) {
        List<MenuRow> rows = users.findVisibleMenuRows(userId);
        Map<String, List<MenuNode>> childrenByParent = new LinkedHashMap<>();
        Map<String, MenuNode> byId = new LinkedHashMap<>();
        for (MenuRow r : rows) {
            String id = r.id();
            String parentId = r.parentId();
            MenuNode node = new MenuNode(
                    id, parentId,
                    r.type(), r.title(),
                    r.path(), r.component(),
                    r.permission(), r.icon(),
                    r.sortOrder(),
                    r.visible(),
                    new ArrayList<>()
            );
            byId.put(id, node);
            childrenByParent.computeIfAbsent(parentId == null ? "__root__" : parentId, k -> new ArrayList<>()).add(node);
        }
        for (MenuNode node : byId.values()) {
            node.children().addAll(childrenByParent.getOrDefault(node.id(), List.of()));
        }
        return childrenByParent.getOrDefault("__root__", List.of());
    }

    private UserInfo toUserInfo(UserProfile row) {
        return new UserInfo(
                row.id(),
                row.username(),
                row.nickname(),
                row.email(),
                row.avatarAssetId()
        );
    }
}
