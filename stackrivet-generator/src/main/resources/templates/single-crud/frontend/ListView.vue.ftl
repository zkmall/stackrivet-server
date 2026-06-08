<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { useI18n } from "vue-i18n";
import { useAuthStore } from "@/stores/auth";
import {
  list${className},
  delete${className},
  type ${className}Vo,
} from "@/api/${resourceName}.api";
import ${className}FormDrawer from "./${className}FormDrawer.vue";
<#assign hasDict = false>
<#list listColumns as c><#if (c.dictCode)?has_content><#assign hasDict = true></#if></#list>
<#if hasDict>
import { useDictLabel } from "@/composables/useDict";
</#if>

// Generated list view for ${tableComment} (single-crud ${templateVersion}).
// i18n: the module title + field labels live in this component's LOCAL message
// scope — translate the zh-CN block below. Chrome (New / Edit / Delete / Actions /
// Yes / No) is NOT redefined here; t() falls back to the global common.* keys
// (fallbackRoot), so the chrome switches language out of the box.
const { t } = useI18n({
  useScope: "local",
  messages: {
    "en-US": {
      title: "${tableComment}",
      f: {
<#list listColumns as c>
<#assign humanLabel = c.fieldLabel?replace("([a-z0-9])([A-Z])", "$1 $2", "r")>
        ${c.fieldName}: "${humanLabel}",
</#list>
      },
    },
    "zh-CN": {
      // Generated from column metadata — same as en until a translator edits it.
      title: "${tableComment}",
      f: {
<#list listColumns as c>
<#assign humanLabel = c.fieldLabel?replace("([a-z0-9])([A-Z])", "$1 $2", "r")>
        ${c.fieldName}: "${humanLabel}",
</#list>
      },
    },
  },
});

const auth = useAuthStore();
const can = (p: string) => auth.hasPermission(p);

// Render null / undefined / empty cells as an em-dash instead of a blank gap,
// so the column reads as "no value" rather than looking like a render bug.
const dash = (v: unknown): string =>
  v === null || v === undefined || v === "" ? "—" : String(v);
<#list listColumns as c>
<#if (c.dictCode)?has_content>
// Map ${c.fieldName} codes to labels from dictionary "${c.dictCode}".
const ${c.fieldName}Label = useDictLabel("${c.dictCode}");
</#if>
</#list>

const loading = ref(false);
const rows = ref<${className}Vo[]>([]);
const total = ref(0);
const query = reactive<{ page: number; pageSize: number }>({ page: 1, pageSize: 20 });
const drawerVisible = ref(false);
const editingId = ref<string | null>(null);

async function load() {
  loading.value = true;
  try {
    const res = await list${className}({ ...query });
    rows.value = res.items;
    total.value = res.total;
  } finally {
    loading.value = false;
  }
}

function onCreate() {
  editingId.value = null;
  drawerVisible.value = true;
}

function onEdit(row: ${className}Vo) {
  editingId.value = row.${idColumn.fieldName} as string;
  drawerVisible.value = true;
}

async function onDelete(row: ${className}Vo) {
  await delete${className}(row.${idColumn.fieldName} as string);
  await load();
}

function onSaved() {
  drawerVisible.value = false;
  load();
}

function onPage(p: number) {
  query.page = p;
  load();
}

onMounted(load);
</script>

<template>
  <div class="sr-${resourceName}">
    <header class="sr-${resourceName}__header">
      <h1 class="sr-${resourceName}__title">{{ t("title") }}</h1>
      <el-button v-if="can('${permissionPrefix}:create')" type="primary" @click="onCreate">
        {{ t("common.createTitle", { name: t("title") }) }}
      </el-button>
    </header>

    <div class="sr-${resourceName}__scroll">
    <el-table :data="rows" v-loading="loading" show-overflow-tooltip border stripe class="sr-${resourceName}__table">
<#list listColumns as c>
<#if (c.dictCode)?has_content>
      <el-table-column prop="${c.fieldName}" :label="t('f.${c.fieldName}')" min-width="120">
        <template #default="{ row }">
          <el-tag disable-transitions>{{ ${c.fieldName}Label(row.${c.fieldName}) }}</el-tag>
        </template>
      </el-table-column>
<#elseif c.javaType == "Boolean">
      <el-table-column prop="${c.fieldName}" :label="t('f.${c.fieldName}')" width="110">
        <template #default="{ row }">
          <el-tag :type="row.${c.fieldName} ? 'success' : 'info'" disable-transitions>
            {{ row.${c.fieldName} ? t("common.yes") : t("common.no") }}
          </el-tag>
        </template>
      </el-table-column>
<#elseif c.javaType == "BigDecimal" || c.javaType == "Integer" || c.javaType == "Long" || c.javaType == "Double">
      <el-table-column prop="${c.fieldName}" :label="t('f.${c.fieldName}')" align="right" class-name="sr-tabular" min-width="120">
        <template #default="{ row }">{{ dash(row.${c.fieldName}) }}</template>
      </el-table-column>
<#else>
      <el-table-column prop="${c.fieldName}" :label="t('f.${c.fieldName}')" min-width="140" show-overflow-tooltip>
        <template #default="{ row }">{{ dash(row.${c.fieldName}) }}</template>
      </el-table-column>
</#if>
</#list>
      <el-table-column :label="t('common.actions')" width="160" fixed="right">
        <template #default="{ row }">
          <el-button v-if="can('${permissionPrefix}:update')" text size="small" @click="onEdit(row)">{{ t("common.edit") }}</el-button>
          <el-button v-if="can('${permissionPrefix}:delete')" text size="small" type="danger" @click="onDelete(row)">
            {{ t("common.delete") }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
    </div>

    <el-pagination
      class="sr-${resourceName}__pager"
      :current-page="query.page"
      :page-size="query.pageSize"
      :total="total"
      layout="prev, pager, next, total"
      @current-change="onPage"
    />

    <${className}FormDrawer v-model:visible="drawerVisible" :id="editingId" @saved="onSaved" />
  </div>
</template>

<style lang="scss" scoped>
@use "@/styles/tokens.scss" as *;

.sr-${resourceName} {
  padding: $space-5 $space-6;

  &__header {
    display: flex;
    justify-content: space-between;
    align-items: flex-end;
    margin-bottom: $space-5;
  }

  &__title {
    font-size: $font-size-heading-lg;
    font-weight: $font-weight-semibold;
    letter-spacing: -0.02em;
    color: $color-ink-strong;
    margin: 0;
  }

  // Full-width fluid: fills the content area on wide screens (el-table fit=true
  // stretches the columns) and scrolls horizontally inside this box when the
  // viewport is narrower than min-width — matches every hand-built list grid.
  &__scroll {
    overflow-x: auto;
  }

  &__table {
    min-width: ${listColumns?size * 150 + 160}px;
  }

  &__pager {
    margin-top: $space-4;
    justify-content: flex-end;
  }
}
</style>
