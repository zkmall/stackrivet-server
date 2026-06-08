package com.stackrivet.observability.trace;

import com.stackrivet.common.web.TraceIdHolder;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the per-request traceId filter.
 * <p>
 * Pure servlet-level test — no Spring context. Drives {@link jakarta.servlet.Filter#doFilter}
 * with Spring's {@link MockHttpServletRequest}/{@link MockHttpServletResponse} and a lambda
 * {@link FilterChain} that snapshots {@link MDC} / {@link TraceIdHolder} state mid-request,
 * which is the only point where the published id is observable.
 */
@DisplayName("TraceIdFilter · per-request id ingest, publish, and cleanup")
class TraceIdFilterTest {

    private static final String HEADER = "X-Trace-Id";
    private static final String MDC_KEY = "traceId";

    private final TraceIdFilter filter = new TraceIdFilter();

    /** ThreadLocal/MDC hygiene: tests share a thread, so leaked state would cross-contaminate. */
    @BeforeEach
    @AfterEach
    void resetThreadState() {
        MDC.clear();
        TraceIdHolder.clear();
    }

    /** Records MDC / holder / response-header state at the instant the chain runs. */
    private record MidChain(String mdc, String holder) {}

    private MidChain invokeAndCapture(MockHttpServletRequest req, MockHttpServletResponse resp) throws Exception {
        AtomicReference<MidChain> seen = new AtomicReference<>();
        FilterChain chain = (request, response) ->
                seen.set(new MidChain(MDC.get(MDC_KEY), TraceIdHolder.current()));
        filter.doFilter(req, resp, chain);
        return seen.get();
    }

    @Nested
    @DisplayName("inbound header handling")
    class Inbound {

        @Test
        @DisplayName("propagates a valid inbound X-Trace-Id unchanged")
        void propagates_valid_inbound() throws Exception {
            String incoming = "550e8400-e29b-41d4-a716-446655440000"; // 36 chars, UUID with dashes
            var req = new MockHttpServletRequest();
            req.addHeader(HEADER, incoming);
            var resp = new MockHttpServletResponse();

            MidChain mid = invokeAndCapture(req, resp);

            assertThat(mid.holder()).isEqualTo(incoming);
            assertThat(mid.mdc()).isEqualTo(incoming);
            assertThat(resp.getHeader(HEADER)).isEqualTo(incoming);
        }

        @Test
        @DisplayName("generates a fresh 16-char hex id when no inbound header is present")
        void generates_when_absent() throws Exception {
            var req = new MockHttpServletRequest();
            var resp = new MockHttpServletResponse();

            MidChain mid = invokeAndCapture(req, resp);

            assertThat(mid.holder())
                    .isNotNull()
                    .hasSize(16)
                    .matches("[0-9a-f]{16}");
            assertThat(resp.getHeader(HEADER)).isEqualTo(mid.holder());
        }

        @Test
        @DisplayName("regenerates when the inbound id is too short (< 8)")
        void regenerates_when_too_short() throws Exception {
            var req = new MockHttpServletRequest();
            req.addHeader(HEADER, "abc123"); // 6 chars
            var resp = new MockHttpServletResponse();

            MidChain mid = invokeAndCapture(req, resp);

            assertThat(mid.holder()).isNotEqualTo("abc123").hasSize(16);
        }

        @Test
        @DisplayName("regenerates when the inbound id is too long (> 64)")
        void regenerates_when_too_long() throws Exception {
            var req = new MockHttpServletRequest();
            req.addHeader(HEADER, "a".repeat(65));
            var resp = new MockHttpServletResponse();

            MidChain mid = invokeAndCapture(req, resp);

            assertThat(mid.holder()).hasSize(16);
        }

        @Test
        @DisplayName("regenerates when the inbound id contains illegal characters")
        void regenerates_when_illegal_chars() throws Exception {
            var req = new MockHttpServletRequest();
            req.addHeader(HEADER, "has space/and:slash"); // spaces, slash, colon not in [A-Za-z0-9_-]
            var resp = new MockHttpServletResponse();

            MidChain mid = invokeAndCapture(req, resp);

            assertThat(mid.holder()).doesNotContain(" ", "/", ":").hasSize(16);
        }

        @Test
        @DisplayName("accepts ids at the inclusive length boundaries (8 and 64)")
        void accepts_boundary_lengths() throws Exception {
            String min = "a".repeat(8);
            String max = "b".repeat(64);

            var reqMin = new MockHttpServletRequest();
            reqMin.addHeader(HEADER, min);
            assertThat(invokeAndCapture(reqMin, new MockHttpServletResponse()).holder()).isEqualTo(min);

            var reqMax = new MockHttpServletRequest();
            reqMax.addHeader(HEADER, max);
            assertThat(invokeAndCapture(reqMax, new MockHttpServletResponse()).holder()).isEqualTo(max);
        }
    }

    @Nested
    @DisplayName("publish + cleanup lifecycle")
    class Lifecycle {

        @Test
        @DisplayName("publishes the same id to MDC, holder, and response header during the chain")
        void publishes_consistently_during_chain() throws Exception {
            var req = new MockHttpServletRequest();
            var resp = new MockHttpServletResponse();

            MidChain mid = invokeAndCapture(req, resp);

            assertThat(mid.mdc()).isNotNull();
            assertThat(mid.holder()).isEqualTo(mid.mdc());
            assertThat(resp.getHeader(HEADER)).isEqualTo(mid.mdc());
        }

        @Test
        @DisplayName("clears MDC and holder after the request completes")
        void clears_after_completion() throws Exception {
            var req = new MockHttpServletRequest();
            var resp = new MockHttpServletResponse();

            invokeAndCapture(req, resp);

            assertThat(MDC.get(MDC_KEY)).isNull();
            assertThat(TraceIdHolder.current()).isNull();
        }

        @Test
        @DisplayName("clears MDC and holder even when the downstream chain throws")
        void clears_even_when_chain_throws() {
            var req = new MockHttpServletRequest();
            var resp = new MockHttpServletResponse();
            FilterChain boom = (request, response) -> {
                throw new IllegalStateException("downstream failure");
            };

            assertThatThrownBy(() -> filter.doFilter(req, resp, boom))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("downstream failure");

            assertThat(MDC.get(MDC_KEY)).isNull();
            assertThat(TraceIdHolder.current()).isNull();
        }
    }
}
