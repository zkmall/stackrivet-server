package com.stackrivet.plugin;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregates every {@link ModuleManifestProvider} on the classpath into an immutable registry,
 * validating platform integrity at startup: no duplicate module ids, and every {@code dependsOn}
 * references an installed module. A dangling dependency or a duplicate id is a packaging bug, so
 * it fails fast at context init rather than surfacing as a confusing runtime error later.
 */
@Component
public class ModuleRegistry {

    private static final String MANIFEST_LOCATION = "classpath*:module.manifest.json";

    private final Map<String, ModuleManifest> byId;

    @Autowired
    public ModuleRegistry(List<ModuleManifestProvider> providers,
                          ApplicationContext applicationContext,
                          ObjectMapper objectMapper) {
        this.byId = indexManifests(combine(providers, loadJsonManifests(applicationContext, objectMapper)), false);
    }

    ModuleRegistry(List<ModuleManifestProvider> providers) {
        this.byId = index(providers);
    }

    /** Package-private + static so it can be unit-tested without a Spring context. */
    static Map<String, ModuleManifest> index(List<ModuleManifestProvider> providers) {
        return indexManifests(providers.stream().map(ModuleManifestProvider::describe).toList(), true);
    }

    static Map<String, ModuleManifest> indexManifests(List<ModuleManifest> manifests, boolean requireKnownDependencies) {
        Map<String, ModuleManifest> map = new LinkedHashMap<>();
        for (ModuleManifest m : manifests) {
            if (map.putIfAbsent(m.id(), m) != null) {
                throw new IllegalStateException("Duplicate module manifest id: " + m.id());
            }
        }
        if (requireKnownDependencies) {
            for (ModuleManifest m : map.values()) {
                for (String dep : m.dependsOn()) {
                    if (!map.containsKey(dep)) {
                        throw new IllegalStateException(
                                "Module '" + m.id() + "' depends on unknown module '" + dep + "'");
                    }
                }
            }
        }
        return Map.copyOf(map);
    }

    private static List<ModuleManifest> combine(List<ModuleManifestProvider> providers,
                                                List<ModuleManifest> jsonManifests) {
        List<ModuleManifest> manifests = new ArrayList<>();
        for (ModuleManifestProvider provider : providers) {
            manifests.add(provider.describe());
        }
        manifests.addAll(jsonManifests);
        return manifests;
    }

    private static List<ModuleManifest> loadJsonManifests(ApplicationContext applicationContext,
                                                          ObjectMapper objectMapper) {
        try {
            Resource[] resources = applicationContext.getResources(MANIFEST_LOCATION);
            List<ModuleManifest> manifests = new ArrayList<>(resources.length);
            var reader = objectMapper.readerFor(ModuleManifest.class)
                    .without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
            for (Resource resource : resources) {
                try (InputStream in = resource.getInputStream()) {
                    manifests.add(reader.readValue(in));
                }
            }
            return manifests;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load module manifests from " + MANIFEST_LOCATION, e);
        }
    }

    public Collection<ModuleManifest> all() {
        return byId.values();
    }

    public ModuleManifest get(String id) {
        return byId.get(id);
    }

    public boolean isInstalled(String id) {
        return byId.containsKey(id);
    }

    public int count() {
        return byId.size();
    }
}
