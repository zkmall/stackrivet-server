package com.stackrivet.plugin;

/**
 * SPI: a module contributes its {@link ModuleManifest} by providing a {@code @Component} that
 * implements this. Mirrors the additive-contributor pattern used elsewhere
 * ({@code TenantTableContributor} / {@code DataScopeTableContributor}): each module declares its
 * identity next to its own code, and {@link ModuleRegistry} aggregates every provider on the
 * classpath — no central edit to add a module.
 */
public interface ModuleManifestProvider {

    ModuleManifest describe();
}
