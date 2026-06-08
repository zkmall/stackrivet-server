package com.stackrivet.system.param.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import tools.jackson.databind.ObjectMapper;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.system.param.dto.ParamCreateRequest;
import com.stackrivet.system.param.dto.ParamUpdateRequest;
import com.stackrivet.system.param.entity.SysParamEntity;
import com.stackrivet.system.param.mapper.SysParamMapper;
import com.stackrivet.system.param.vo.SysParamResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link SysParamServiceImpl} business rules.
 * <p>
 * Covers invariants without a database:
 * <ul>
 *   <li>uniqueness on {@code (tenant_id, param_key)} → 409</li>
 *   <li>value validation per {@code valueType} (string / number / boolean / json) → 400</li>
 *   <li>encrypted-flag redaction in {@link SysParamResponse}</li>
 *   <li>404 on unknown id (get / update / delete)</li>
 *   <li>defaults for {@code scope}, {@code encrypted}, {@code valueType}</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SysParamServiceImpl · business rules")
class SysParamServiceImplTest {

    @Mock SysParamMapper mapper;
    final ObjectMapper objectMapper = new ObjectMapper();

    SysParamServiceImpl service;

    @BeforeEach
    void setUp() {
        // Every authenticated path sets TenantContext before the service runs.
        TenantContext.set("default");
        service = new SysParamServiceImpl(mapper, objectMapper,
                new com.stackrivet.common.id.SnowflakeIdGenerator());
    }

    @AfterEach
    void cleanTenant() {
        TenantContext.clear();
    }

    // ---------------------------------------------------------------- value validation

    @Test
    @DisplayName("validateValue · string passes any non-null")
    void value_string_passes_any() {
        service.validateValue("string", "anything-goes");
        service.validateValue("string", "");
    }

    @Test
    @DisplayName("validateValue · number accepts integers, decimals, signed; rejects 'abc'")
    void value_number() {
        service.validateValue("number", "0");
        service.validateValue("number", "-3.1415");
        service.validateValue("number", "1e10");
        assertThatThrownBy(() -> service.validateValue("number", "abc"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_PARAM_VALUE_INVALID_400"));
    }

    @Test
    @DisplayName("validateValue · boolean accepts true/false; rejects 'yes'")
    void value_boolean() {
        service.validateValue("boolean", "true");
        service.validateValue("boolean", "false");
        assertThatThrownBy(() -> service.validateValue("boolean", "yes"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_PARAM_VALUE_INVALID_400"));
        assertThatThrownBy(() -> service.validateValue("boolean", "TRUE"))
                .isInstanceOf(BusinessException.class); // case-sensitive
    }

    @Test
    @DisplayName("validateValue · json accepts object/array; rejects '{broken'")
    void value_json() {
        service.validateValue("json", "{\"k\":1}");
        service.validateValue("json", "[1,2,3]");
        service.validateValue("json", "true"); // RFC 8259 allows scalars at top level
        assertThatThrownBy(() -> service.validateValue("json", "{broken"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_PARAM_VALUE_INVALID_400"));
    }

    @Test
    @DisplayName("validateValue · unknown valueType rejected")
    void value_unknown_type() {
        assertThatThrownBy(() -> service.validateValue("xml", "<a/>"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_PARAM_VALUE_INVALID_400"));
    }

    @Test
    @DisplayName("validateValue · null value rejected")
    void value_null_rejected() {
        assertThatThrownBy(() -> service.validateValue("string", null))
                .isInstanceOf(BusinessException.class);
    }

    // ---------------------------------------------------------------- create

    @Test
    @DisplayName("create · refuses duplicate (tenant_id, param_key) with 409")
    @SuppressWarnings("unchecked")
    void create_throws_409_on_duplicate_key() {
        SysParamEntity existing = new SysParamEntity();
        existing.setParamKey("max.upload.size");
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(existing);

        ParamCreateRequest req = new ParamCreateRequest(
                "max.upload.size", "100", "number", "system", false, null);
        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_PARAM_DUPLICATED_409"));
        verify(mapper, never()).insert(any(SysParamEntity.class));
    }

    @Test
    @DisplayName("create · rejects body where value does not match valueType (400)")
    void create_value_type_mismatch_400() {
        ParamCreateRequest req = new ParamCreateRequest(
                "feature.enabled", "maybe", "boolean", null, false, null);
        // No need to mock selectOne — validation runs before uniqueness check would
        // hit the DB, so the test catches the 400 path cleanly.
        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_PARAM_VALUE_INVALID_400"));
        verify(mapper, never()).insert(any(SysParamEntity.class));
    }

    @Test
    @DisplayName("create · happy path · id starts with P, defaults applied, tenant_id='default'")
    @SuppressWarnings("unchecked")
    void create_happy_path_defaults() {
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(null);
        when(mapper.insert(any(SysParamEntity.class))).thenReturn(1);

        // omit scope, encrypted, valueType — exercises default branches
        ParamCreateRequest req = new ParamCreateRequest(
                "demo.key", "hello", null, null, null, "demo only");
        SysParamEntity result = service.create(req);

        ArgumentCaptor<SysParamEntity> captor = ArgumentCaptor.forClass(SysParamEntity.class);
        verify(mapper, times(1)).insert(captor.capture());
        SysParamEntity inserted = captor.getValue();
        assertThat(inserted.getId()).startsWith("P").hasSize(32);
        assertThat(inserted.getTenantId()).isEqualTo("default");
        assertThat(inserted.getValueType()).isEqualTo("string"); // default
        assertThat(inserted.getScope()).isEqualTo("system");     // default
        assertThat(inserted.getEncrypted()).isFalse();           // default
        assertThat(result).isSameAs(inserted);
    }

    // ---------------------------------------------------------------- update

    @Test
    @DisplayName("update · 404 on missing")
    void update_404() {
        when(mapper.selectById("PX")).thenReturn(null);
        ParamUpdateRequest req = new ParamUpdateRequest("new", null, null, null, null);
        assertThatThrownBy(() -> service.update("PX", req))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_PARAM_NOT_FOUND_404"));
    }

    @Test
    @DisplayName("update · re-validates value against (possibly new) valueType")
    void update_revalidates_value() {
        SysParamEntity existing = new SysParamEntity();
        existing.setId("P000000001");
        existing.setParamKey("feature.enabled");
        existing.setValue("true");
        existing.setValueType("boolean");
        when(mapper.selectById("P000000001")).thenReturn(existing);

        // Caller flips type to number but leaves value as "true" → must reject.
        ParamUpdateRequest req = new ParamUpdateRequest(null, "number", null, null, null);
        assertThatThrownBy(() -> service.update("P000000001", req))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_PARAM_VALUE_INVALID_400"));
    }

    @Test
    @DisplayName("update · partial merge persists only provided fields")
    void update_partial_merge() {
        SysParamEntity existing = new SysParamEntity();
        existing.setId("P000000001");
        existing.setParamKey("max.upload.size");
        existing.setValue("100");
        existing.setValueType("number");
        existing.setScope("system");
        existing.setEncrypted(false);
        existing.setRemark("orig");
        when(mapper.selectById("P000000001")).thenReturn(existing);
        when(mapper.updateById(any(SysParamEntity.class))).thenReturn(1);

        // Only change remark.
        ParamUpdateRequest req = new ParamUpdateRequest(null, null, null, null, "updated remark");
        SysParamEntity result = service.update("P000000001", req);
        assertThat(result.getValue()).isEqualTo("100");          // unchanged
        assertThat(result.getRemark()).isEqualTo("updated remark"); // applied
    }

    // ---------------------------------------------------------------- delete

    @Test
    @DisplayName("delete · happy path")
    void delete_happy() {
        SysParamEntity existing = new SysParamEntity();
        existing.setId("P000000099");
        when(mapper.selectById("P000000099")).thenReturn(existing);
        when(mapper.deleteById(eq("P000000099"))).thenReturn(1);

        service.delete("P000000099");
        verify(mapper, times(1)).deleteById("P000000099");
    }

    @Test
    @DisplayName("delete · 404 on missing")
    void delete_404() {
        when(mapper.selectById("PX")).thenReturn(null);
        assertThatThrownBy(() -> service.delete("PX"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode())
                        .isEqualTo("SYSTEM_PARAM_NOT_FOUND_404"));
    }

    // ---------------------------------------------------------------- VO redaction

    @Test
    @DisplayName("SysParamResponse.from · encrypted=true redacts value to '********'")
    void vo_redacts_encrypted_value() {
        SysParamEntity e = new SysParamEntity();
        e.setId("P1");
        e.setParamKey("api.secret");
        e.setValue("example-sensitive-value");
        e.setValueType("string");
        e.setEncrypted(true);

        SysParamResponse vo = SysParamResponse.from(e);
        assertThat(vo).isNotNull();
        assertThat(vo.value()).isEqualTo("********");
        assertThat(vo.encrypted()).isTrue();
        // sanity: original entity untouched
        assertThat(e.getValue()).isEqualTo("example-sensitive-value");
    }

    @Test
    @DisplayName("SysParamResponse.from · encrypted=false leaves value untouched")
    void vo_passes_through_when_not_encrypted() {
        SysParamEntity e = new SysParamEntity();
        e.setId("P2");
        e.setParamKey("max.upload.size");
        e.setValue("100");
        e.setValueType("number");
        e.setEncrypted(false);

        SysParamResponse vo = SysParamResponse.from(e);
        assertThat(vo.value()).isEqualTo("100");
    }
}
