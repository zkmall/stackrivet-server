package com.stackrivet.audit.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.audit.dto.ExceptionLogQueryRequest;
import com.stackrivet.audit.dto.LoginLogQueryRequest;
import com.stackrivet.audit.dto.OperationLogQueryRequest;
import com.stackrivet.audit.entity.ExceptionLogEntity;
import com.stackrivet.audit.entity.LoginLogEntity;
import com.stackrivet.audit.entity.OperationLogEntity;
import com.stackrivet.audit.mapper.ExceptionLogMapper;
import com.stackrivet.audit.mapper.LoginLogMapper;
import com.stackrivet.audit.mapper.OperationLogMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the three audit-log service implementations. Each test covers
 * the {@code record} + {@code page} surface — id-generation prefix, capture of
 * input, and pagination defaults. Mockito only; no Spring context.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Audit log services · record + page")
class AuditLogServicesTest {

    @Nested
    @DisplayName("OperationLogServiceImpl")
    class OperationLog {
        @Mock OperationLogMapper mapper;

        @Test
        @DisplayName("record · id with O prefix when caller leaves id null")
        void record_assigns_o_prefix() {
            OperationLogServiceImpl svc = new OperationLogServiceImpl(mapper, new com.stackrivet.common.id.SnowflakeIdGenerator());
            when(mapper.insert(any(OperationLogEntity.class))).thenReturn(1);

            OperationLogEntity e = new OperationLogEntity();
            e.setMethod("POST");
            e.setPath("/api/v1/users");
            e.setSuccess(true);
            svc.record(e);

            ArgumentCaptor<OperationLogEntity> captor = ArgumentCaptor.forClass(OperationLogEntity.class);
            verify(mapper, times(1)).insert(captor.capture());
            assertThat(captor.getValue().getId()).startsWith("O").hasSize(32);
            assertThat(captor.getValue().getMethod()).isEqualTo("POST");
        }

        @Test
        @DisplayName("record · preserves caller-supplied id")
        void record_keeps_explicit_id() {
            OperationLogServiceImpl svc = new OperationLogServiceImpl(mapper, new com.stackrivet.common.id.SnowflakeIdGenerator());
            when(mapper.insert(any(OperationLogEntity.class))).thenReturn(1);
            OperationLogEntity e = new OperationLogEntity();
            e.setId("O000000001");
            e.setMethod("GET");
            e.setPath("/x");
            e.setSuccess(true);
            svc.record(e);
            ArgumentCaptor<OperationLogEntity> captor = ArgumentCaptor.forClass(OperationLogEntity.class);
            verify(mapper).insert(captor.capture());
            assertThat(captor.getValue().getId()).isEqualTo("O000000001");
        }

        @Test
        @DisplayName("page · query defaults applied")
        @SuppressWarnings("unchecked")
        void page_defaults() {
            OperationLogServiceImpl svc = new OperationLogServiceImpl(mapper, new com.stackrivet.common.id.SnowflakeIdGenerator());
            when(mapper.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(new Page<>(1, 20));

            OperationLogQueryRequest q = new OperationLogQueryRequest(
                    null, null, null, null, null, null, null, null);
            svc.page(q);

            ArgumentCaptor<Page<OperationLogEntity>> captor = ArgumentCaptor.forClass(Page.class);
            verify(mapper).selectPage(captor.capture(), any(Wrapper.class));
            assertThat(captor.getValue().getCurrent()).isEqualTo(1L);
            assertThat(captor.getValue().getSize()).isEqualTo(20L);
        }
    }

    @Nested
    @DisplayName("LoginLogServiceImpl")
    class LoginLog {
        @Mock LoginLogMapper mapper;

        @Test
        @DisplayName("record · id with L prefix")
        void record_assigns_l_prefix() {
            LoginLogServiceImpl svc = new LoginLogServiceImpl(mapper, new com.stackrivet.common.id.SnowflakeIdGenerator());
            when(mapper.insert(any(LoginLogEntity.class))).thenReturn(1);
            LoginLogEntity e = new LoginLogEntity();
            e.setUsername("admin");
            e.setSuccess(true);
            svc.record(e);
            ArgumentCaptor<LoginLogEntity> captor = ArgumentCaptor.forClass(LoginLogEntity.class);
            verify(mapper).insert(captor.capture());
            assertThat(captor.getValue().getId()).startsWith("L").hasSize(32);
        }

        @Test
        @DisplayName("page · default pageSize=20, max=200")
        @SuppressWarnings("unchecked")
        void page_caps_size() {
            LoginLogServiceImpl svc = new LoginLogServiceImpl(mapper, new com.stackrivet.common.id.SnowflakeIdGenerator());
            when(mapper.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(new Page<>(1, 200));

            // request a 500-page size — should be clamped to 200
            LoginLogQueryRequest q = new LoginLogQueryRequest(null, null, null, null, 1, 500);
            svc.page(q);

            ArgumentCaptor<Page<LoginLogEntity>> captor = ArgumentCaptor.forClass(Page.class);
            verify(mapper).selectPage(captor.capture(), any(Wrapper.class));
            assertThat(captor.getValue().getSize()).isEqualTo(200L);
        }
    }

    @Nested
    @DisplayName("ExceptionLogServiceImpl")
    class ExceptionLog {
        @Mock ExceptionLogMapper mapper;

        @Test
        @DisplayName("record · id with E prefix")
        void record_assigns_e_prefix() {
            ExceptionLogServiceImpl svc = new ExceptionLogServiceImpl(mapper, new com.stackrivet.common.id.SnowflakeIdGenerator());
            when(mapper.insert(any(ExceptionLogEntity.class))).thenReturn(1);
            ExceptionLogEntity e = new ExceptionLogEntity();
            e.setExceptionType("RuntimeException");
            svc.record(e);
            ArgumentCaptor<ExceptionLogEntity> captor = ArgumentCaptor.forClass(ExceptionLogEntity.class);
            verify(mapper).insert(captor.capture());
            assertThat(captor.getValue().getId()).startsWith("E").hasSize(32);
        }

        @Test
        @DisplayName("page · invalid pageSize clamped to default 20")
        @SuppressWarnings("unchecked")
        void page_negative_size_to_default() {
            ExceptionLogServiceImpl svc = new ExceptionLogServiceImpl(mapper, new com.stackrivet.common.id.SnowflakeIdGenerator());
            when(mapper.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(new Page<>(1, 20));
            ExceptionLogQueryRequest q = new ExceptionLogQueryRequest(null, null, null, null, null, 0, -3);
            svc.page(q);
            ArgumentCaptor<Page<ExceptionLogEntity>> captor = ArgumentCaptor.forClass(Page.class);
            verify(mapper).selectPage(captor.capture(), any(Wrapper.class));
            assertThat(captor.getValue().getCurrent()).isEqualTo(1L);
            assertThat(captor.getValue().getSize()).isEqualTo(20L);
        }
    }
}
