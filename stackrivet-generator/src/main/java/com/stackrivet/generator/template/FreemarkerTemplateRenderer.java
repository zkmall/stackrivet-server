package com.stackrivet.generator.template;

import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateExceptionHandler;
import org.springframework.stereotype.Component;

import java.io.StringWriter;
import java.util.Map;

/**
 * Freemarker-backed {@link TemplateRenderer}. Templates live on the classpath
 * under {@code /templates/} (packaged in the generator jar). Configured to fail
 * fast on a missing variable so a template bug surfaces at generation time, not
 * as silently-blank output (CG-FR §3.7 — generation must be governed, not lossy).
 */
@Component
public class FreemarkerTemplateRenderer implements TemplateRenderer {

    private final Configuration configuration;

    public FreemarkerTemplateRenderer() {
        this.configuration = new Configuration(Configuration.VERSION_2_3_34);
        this.configuration.setClassLoaderForTemplateLoading(
                getClass().getClassLoader(), "templates");
        this.configuration.setDefaultEncoding("UTF-8");
        this.configuration.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
        this.configuration.setLogTemplateExceptions(false);
        this.configuration.setWrapUncheckedExceptions(true);
        this.configuration.setFallbackOnNullLoopVariable(false);
        this.configuration.setNumberFormat("computer"); // no thousands separators in generated code
    }

    @Override
    public String render(String templatePath, Map<String, Object> model) {
        try {
            Template template = configuration.getTemplate(templatePath);
            StringWriter out = new StringWriter();
            template.process(model, out);
            return out.toString();
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.GENERATOR_TEMPLATE_RENDER_FAILED_500, templatePath, e.getMessage());
        }
    }
}
