package com.stackrivet.plugin;

import java.util.List;
import java.util.Set;

/**
 * A module's self-description. Each StackRivet module declares one via a
 * {@link ModuleManifestProvider} so the platform can introspect what is installed
 * and validate inter-module dependencies.
 */
public record ModuleManifest(
        String id,
        String name,
        String version,
        String description,
        List<String> dependsOn,
        Set<String> capabilities) {

    public ModuleManifest {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("module id must be non-blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("module name must be non-blank");
        }
        if (version == null || version.isBlank()) {
            throw new IllegalArgumentException("module version must be non-blank");
        }
        dependsOn = dependsOn == null ? List.of() : List.copyOf(dependsOn);
        capabilities = capabilities == null ? Set.of() : Set.copyOf(capabilities);
    }
}
