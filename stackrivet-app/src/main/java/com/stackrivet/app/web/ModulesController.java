package com.stackrivet.app.web;

import com.stackrivet.common.web.R;
import com.stackrivet.plugin.ModuleManifest;
import com.stackrivet.plugin.ModuleRegistry;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collection;

/**
 * Platform-introspection endpoint: which modules are installed, with their version,
 * dependencies, and declared capabilities — sourced from the {@link ModuleRegistry}.
 */
@RestController
@RequestMapping("/api/v1/modules")
public class ModulesController {

    private final ModuleRegistry registry;

    public ModulesController(ModuleRegistry registry) {
        this.registry = registry;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public R<Collection<ModuleManifest>> list() {
        return R.ok(registry.all());
    }
}
