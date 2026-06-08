package com.stackrivet.generator.template;

import java.util.Map;

/**
 * SPI for rendering a named template against a model (CG-FR §3.8). The default
 * implementation is Freemarker; the interface keeps the generation pipeline free
 * of any concrete template-engine type so the engine can be swapped or a Pro
 * template editor can supply a different renderer.
 */
public interface TemplateRenderer {

    /**
     * @param templatePath classpath-relative path under {@code templates/}, e.g.
     *                      {@code single-crud/backend/Entity.java.ftl}
     * @param model        template variables
     * @return rendered text
     */
    String render(String templatePath, Map<String, Object> model);
}
