package ${packageName}.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import ${packageName}.dto.${className}CreateRequest;
import ${packageName}.dto.${className}QueryRequest;
import ${packageName}.dto.${className}UpdateRequest;
import ${packageName}.entity.${className}Entity;

/** Generated service for ${tableComment} (template single-crud ${templateVersion}). */
public interface ${className}Service {

    Page<${className}Entity> page(${className}QueryRequest query);

    ${className}Entity getById(String id);

    ${className}Entity create(${className}CreateRequest request);

    ${className}Entity update(String id, ${className}UpdateRequest request);

    void delete(String id);
}
