package com.stackrivet.common.security;

/**
 * The single typed contract for "the id of the currently authenticated user."
 *
 * <p>Before this interface existed, every consumer invented its own way to read
 * the caller id off the Spring {@code Authentication} principal, and each got it
 * subtly wrong:
 * <ul>
 *   <li>the audit module used reflection ({@code principal.getClass().getMethod("getId")}),
 *       which threw {@code NoSuchMethodException} on the JWT principal record
 *       (whose accessor is {@code userId()}, not {@code getId()}) → audit
 *       {@code user_id} was silently NULL for every JWT-authenticated action;</li>
 *   <li>the asset module used {@code auth.getName()}, which fell through to the
 *       principal record's {@code toString()} → it returned the username instead
 *       of the user id.</li>
 * </ul>
 *
 * <p>Both bugs share one root cause: there was no shared type. Every principal
 * that can reach a protected endpoint MUST implement this interface so that
 * downstream code can resolve the id with a single {@code instanceof} check
 * instead of reflection or string fall-through.
 *
 * <p>This interface lives in {@code stackrivet-common} (the dependency-graph leaf)
 * and references no Spring Security type, so security, audit, and asset can all
 * depend on it without coupling to each other.
 */
public interface AuthenticatedUserPrincipal {

    /**
     * @return the authenticated user's stable id (the {@code sr_sys_user.id}
     *         prefixed string id, e.g. {@code U000000001}). Never {@code null} for a
     *         genuinely authenticated principal.
     */
    String userId();
}
