package com.stackrivet.common.web;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class RTest {

    @Test
    void ok_withNoData_returnsZeroCodeAndNullPayload() {
        R<Object> r = R.ok();
        assertEquals(R.OK_CODE, r.getCode());
        assertEquals(R.OK_MESSAGE, r.getMessage());
        assertNull(r.getData());
    }

    @Test
    void ok_withData_carriesPayload() {
        R<String> r = R.ok("hello");
        assertEquals("hello", r.getData());
    }

    @Test
    void error_carriesCustomCodeAndMessage() {
        R<Object> r = R.error("VALIDATION_400", "field required");
        assertEquals("VALIDATION_400", r.getCode());
        assertEquals("field required", r.getMessage());
    }

    @Test
    void traceId_isReadFromHolder() {
        TraceIdHolder.set("01J-test");
        try {
            R<Object> r = R.ok();
            assertEquals("01J-test", r.getTraceId());
        } finally {
            TraceIdHolder.clear();
        }
        R<Object> after = R.ok();
        assertNotNull(after);
        assertNull(after.getTraceId());
    }
}
