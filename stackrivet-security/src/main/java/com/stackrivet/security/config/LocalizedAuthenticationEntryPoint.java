package com.stackrivet.security.config;

import tools.jackson.databind.ObjectMapper;
import com.stackrivet.common.web.R;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import java.io.IOException;
import java.util.Locale;

/**
 * Writes a localized {@link R} error envelope for unauthenticated requests
 * instead of an empty-body 401.
 *
 * <p>Replaces {@code HttpStatusEntryPoint(UNAUTHORIZED)} which returned
 * {@code Content-Length: 0}. The {@code message} resolves from {@code error.AUTH_401}
 * in the caller's language (capability {@code api-localization}).
 *
 * <p><b>Locale source:</b> this entry point fires inside the Security filter
 * chain, BEFORE the DispatcherServlet populates {@code LocaleContextHolder} via
 * the {@code AcceptHeaderLocaleResolver}. So it reads {@link HttpServletRequest#getLocale()}
 * directly — the servlet container's best match from the {@code Accept-Language}
 * header (server default when the header is absent). The {@code traceId} comes
 * from {@code R.error} → {@code TraceIdHolder.current()}, populated by the
 * {@code TraceIdFilter} which runs ahead of the security chain, so the body's
 * traceId matches the {@code X-Trace-Id} response header.
 */
public class LocalizedAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final MessageSource messageSource;
    private final ObjectMapper objectMapper;

    public LocalizedAuthenticationEntryPoint(MessageSource messageSource, ObjectMapper objectMapper) {
        this.messageSource = messageSource;
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        Locale locale = request.getLocale();
        String message = messageSource.getMessage(
                "error.AUTH_401", null, "Authentication required", locale);

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), R.error("AUTH_401", message));
    }
}
