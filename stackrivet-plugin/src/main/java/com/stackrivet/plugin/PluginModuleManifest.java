package com.stackrivet.plugin;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * The plugin module's own {@link ModuleManifest} — the reference example
 * convention. Other modules adopt it by adding a {@code @Component} implementing
 * {@link ModuleManifestProvider} next to their own code.
 */
@Component
public class PluginModuleManifest implements ModuleManifestProvider {

    @Override
    public ModuleManifest describe() {
        return new ModuleManifest(
                "plugin",
                "StackRivet Plugin / Module Manifest",
                "0.1.0",
                "Module manifest contract + registry; the platform's module-introspection seam.",
                List.of(),
                Set.of("module-manifest", "module-registry"));
    }
}
