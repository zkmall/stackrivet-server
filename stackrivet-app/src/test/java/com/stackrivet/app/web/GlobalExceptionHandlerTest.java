package com.stackrivet.app.web;

import com.stackrivet.common.web.R;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the framework-exception → HTTP status mappings added in
 * fix-exception-status-mapping. The audit SPI is absent (Optional.empty) and the
 * message source resolves to the fallback, so these assert status + code only.
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler(Optional.empty(), new StaticMessageSource());

    @Test
    @DisplayName("unknown route → 404 NOT_FOUND_404 (not 500)")
    void no_resource_maps_to_404() {
        ResponseEntity<R<Void>> resp =
                handler.handleNoResource(new NoResourceFoundException(HttpMethod.GET, "/api/v1/nope", "/api/v1/nope"));
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(resp.getBody().getCode()).isEqualTo("NOT_FOUND_404");
    }

    @Test
    @DisplayName("data-integrity violation → 409 CONFLICT_409 with a generic, non-leaky message")
    void data_integrity_maps_to_409() {
        ResponseEntity<R<Void>> resp = handler.handleDataIntegrity(
                new DataIntegrityViolationException("Duplicate entry 'default-admin' for key 'uk_user_tenant_username'"));
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(resp.getBody().getCode()).isEqualTo("CONFLICT_409");
        // the raw constraint name / SQL must NOT leak into the client message
        assertThat(resp.getBody().getMessage()).doesNotContain("uk_user_tenant_username", "Duplicate entry");
    }

    @Test
    @DisplayName("missing/invalid request param → 400 VALIDATION_400")
    void bad_request_maps_to_400() {
        ResponseEntity<R<Void>> resp =
                handler.handleBadRequest(new MissingServletRequestParameterException("page", "Integer"));
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(resp.getBody().getCode()).isEqualTo("VALIDATION_400");
    }

    @Test
    @DisplayName("unsupported method → 405 METHOD_NOT_ALLOWED_405")
    void method_not_supported_maps_to_405() {
        ResponseEntity<R<Void>> resp =
                handler.handleMethodNotSupported(new HttpRequestMethodNotSupportedException("DELETE"));
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(resp.getBody().getCode()).isEqualTo("METHOD_NOT_ALLOWED_405");
    }
}
