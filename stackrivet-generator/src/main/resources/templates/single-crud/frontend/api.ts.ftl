import { apiClient, type PageResponse } from "@/api/client";

/** Mirrors ${packageName}.vo.${className}Response. Generated (single-crud ${templateVersion}). */
export interface ${className}Vo {
<#list columns?filter(c -> c.columnName != "tenant_id" && c.columnName != "deleted" && c.columnName != "deleted_at") as c>
  ${c.fieldName}: ${c.tsType} | null;
</#list>
}

export interface ${className}Query {
<#list queryColumns as c>
  ${c.fieldName}?: ${c.tsType};
</#list>
  page?: number;
  pageSize?: number;
}

export interface ${className}Payload {
<#list formColumns as c>
  ${c.fieldName}?: ${c.tsType};
</#list>
}

const BASE = "/${resourcePath}";

export function list${className}(query: ${className}Query = {}): Promise<PageResponse<${className}Vo>> {
  return apiClient.get<unknown, PageResponse<${className}Vo>>(BASE, { params: query });
}

export function get${className}(id: string): Promise<${className}Vo> {
  return apiClient.get<unknown, ${className}Vo>(BASE + "/" + id);
}

export function create${className}(payload: ${className}Payload): Promise<${className}Vo> {
  return apiClient.post<unknown, ${className}Vo>(BASE, payload);
}

export function update${className}(id: string, payload: ${className}Payload): Promise<${className}Vo> {
  return apiClient.put<unknown, ${className}Vo>(BASE + "/" + id, payload);
}

export function delete${className}(id: string): Promise<void> {
  return apiClient.delete<unknown, void>(BASE + "/" + id);
}
