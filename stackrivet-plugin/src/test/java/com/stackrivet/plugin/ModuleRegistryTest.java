package com.stackrivet.plugin;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The platform-integrity contract: the registry aggregates manifests and fails fast on
 * a duplicate id or a dependency on a module that is not installed.
 */
@DisplayName("ModuleRegistry · aggregation + dependency integrity")
class ModuleRegistryTest {

    private static ModuleManifestProvider provider(ModuleManifest m) {
        return () -> m;
    }

    private static ModuleManifest mod(String id, String... deps) {
        return new ModuleManifest(id, id + " name", "1.0", "desc", List.of(deps), Set.of());
    }

    @Test
    @DisplayName("aggregates providers and resolves dependencies between installed modules")
    void aggregates_and_resolves() {
        var reg = new ModuleRegistry(List.of(provider(mod("common")), provider(mod("system", "common"))));
        assertThat(reg.count()).isEqualTo(2);
        assertThat(reg.isInstalled("system")).isTrue();
        assertThat(reg.get("system").dependsOn()).containsExactly("common");
        assertThat(reg.all()).hasSize(2);
    }

    @Test
    @DisplayName("rejects a duplicate module id")
    void rejects_duplicate_id() {
        assertThatThrownBy(() -> new ModuleRegistry(List.of(provider(mod("x")), provider(mod("x")))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Duplicate module manifest id: x");
    }

    @Test
    @DisplayName("rejects a dependency on a module that is not installed")
    void rejects_dangling_dependency() {
        assertThatThrownBy(() -> new ModuleRegistry(List.of(provider(mod("a", "ghost")))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("depends on unknown module 'ghost'");
    }

    @Test
    @DisplayName("resource manifests can reference platform modules that do not publish manifests yet")
    void resource_manifests_allow_external_dependency_ids() {
        var map = ModuleRegistry.indexManifests(List.of(mod("stackrivet-asset", "stackrivet-common")), false);

        assertThat(map).containsKey("stackrivet-asset");
    }

    @Test
    @DisplayName("loads JSON resource manifests and ignores future fields")
    void loads_json_resource_manifests() throws Exception {
        ApplicationContext context = mock(ApplicationContext.class);
        Resource manifest = new ByteArrayResource("""
                {
                  "id": "stackrivet-asset",
                  "name": "Asset Service",
                  "version": "1.0",
                  "description": "Asset module",
                  "dependsOn": ["stackrivet-common"],
                  "capabilities": ["asset:upload"],
                  "futureField": "ignored"
                }
                """.getBytes(StandardCharsets.UTF_8));
        when(context.getResources("classpath*:module.manifest.json")).thenReturn(new Resource[] { manifest });

        var registry = new ModuleRegistry(List.of(), context, new ObjectMapper());

        assertThat(registry.get("stackrivet-asset").capabilities()).containsExactly("asset:upload");
    }
}
