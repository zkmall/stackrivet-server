<script setup lang="ts">
import { reactive, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import type { FormInstance, FormRules } from "element-plus";
import {
  get${className},
  create${className},
  update${className},
  type ${className}Payload,
} from "@/api/${resourceName}.api";
<#assign hasDictSelect = false>
<#list formColumns as c><#if c.controlType == "select" && (c.dictCode)?has_content><#assign hasDictSelect = true></#if></#list>
<#if hasDictSelect>
import { useDictOptions } from "@/composables/useDict";
</#if>

// Generated create/update drawer for ${tableComment} (single-crud ${templateVersion}).
// i18n: title + field labels are LOCAL (translate the zh-CN block); the drawer
// title, required-message, placeholders and Cancel / Save fall back to the global
// common.* keys, so the chrome switches language out of the box.
const { t } = useI18n({
  useScope: "local",
  messages: {
    "en-US": {
      title: "${tableComment}",
      f: {
<#list formColumns as c>
<#assign humanLabel = c.fieldLabel?replace("([a-z0-9])([A-Z])", "$1 $2", "r")>
        ${c.fieldName}: "${humanLabel}",
</#list>
      },
    },
    "zh-CN": {
      // Generated from column metadata — same as en until a translator edits it.
      title: "${tableComment}",
      f: {
<#list formColumns as c>
<#assign humanLabel = c.fieldLabel?replace("([a-z0-9])([A-Z])", "$1 $2", "r")>
        ${c.fieldName}: "${humanLabel}",
</#list>
      },
    },
  },
});

const props = defineProps<{ visible: boolean; id: string | null }>();
const emit = defineEmits<{ (e: "update:visible", v: boolean): void; (e: "saved"): void }>();

const submitting = ref(false);
const formRef = ref<FormInstance>();
const form = reactive<${className}Payload>({});
<#list formColumns as c>
<#if c.controlType == "select" && (c.dictCode)?has_content>
// Options for ${c.fieldName} load from dictionary "${c.dictCode}".
const ${c.fieldName}Options = useDictOptions("${c.dictCode}");
</#if>
</#list>

// Real validation, derived from NOT NULL columns — the asterisk is backed by an
// actual rule, so Save is blocked (not just decorated) when a required field is empty.
const rules: FormRules = {
<#list formColumns as c>
<#if !c.nullable>
  ${c.fieldName}: [{ required: true, message: t("common.requiredField", { field: t("f.${c.fieldName}") }), trigger: "${(c.controlType == "select" || c.controlType == "switch" || c.controlType == "date" || c.controlType == "datetime")?then("change", "blur")}" }],
</#if>
</#list>
};

function reset() {
<#list formColumns as c>
  form.${c.fieldName} = undefined;
</#list>
  formRef.value?.clearValidate();
}

watch(
  () => props.visible,
  async (v) => {
    if (!v) return;
    reset();
    if (props.id) {
      const data = await get${className}(props.id);
<#list formColumns as c>
      form.${c.fieldName} = data.${c.fieldName} ?? undefined;
</#list>
    }
  },
);

async function submit() {
  if (formRef.value) {
    const valid = await formRef.value.validate().then(() => true).catch(() => false);
    if (!valid) return;
  }
  submitting.value = true;
  try {
    if (props.id) await update${className}(props.id, { ...form });
    else await create${className}({ ...form });
    emit("saved");
    close();
  } finally {
    submitting.value = false;
  }
}

function close() {
  emit("update:visible", false);
}
</script>

<template>
  <el-drawer
    :model-value="visible"
    :title="id ? t('common.editTitle', { name: t('title') }) : t('common.createTitle', { name: t('title') })"
    size="480px"
    class="sr-${resourceName}-form"
    @update:model-value="close"
  >
    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
    >
<#list formColumns as c>
      <el-form-item :label="t('f.${c.fieldName}')" prop="${c.fieldName}">
<#if c.controlType == "switch">
        <el-switch v-model="form.${c.fieldName}" />
<#elseif c.controlType == "number" && c.tsType == "number">
        <el-input-number v-model="form.${c.fieldName}" :controls="false" class="sr-${resourceName}-form__full" :placeholder="t('common.enterPlaceholder', { field: t('f.${c.fieldName}') })" />
<#elseif c.controlType == "number">
        <el-input v-model="form.${c.fieldName}" inputmode="decimal" :placeholder="t('common.enterPlaceholder', { field: t('f.${c.fieldName}') })" />
<#elseif c.controlType == "date">
        <el-date-picker v-model="form.${c.fieldName}" type="date" value-format="YYYY-MM-DD" class="sr-${resourceName}-form__full" :placeholder="t('common.selectPlaceholder', { field: t('f.${c.fieldName}') })" />
<#elseif c.controlType == "datetime">
        <el-date-picker v-model="form.${c.fieldName}" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" class="sr-${resourceName}-form__full" :placeholder="t('common.selectPlaceholder', { field: t('f.${c.fieldName}') })" />
<#elseif c.controlType == "textarea">
        <el-input v-model="form.${c.fieldName}" type="textarea" :rows="3" :placeholder="t('common.enterPlaceholder', { field: t('f.${c.fieldName}') })" />
<#elseif c.controlType == "asset">
        <AssetUploader v-model="form.${c.fieldName}" />
<#elseif c.controlType == "select">
        <el-select v-model="form.${c.fieldName}" :placeholder="t('common.selectPlaceholder', { field: t('f.${c.fieldName}') })" class="sr-${resourceName}-form__full">
<#if (c.dictCode)?has_content>
          <el-option
            v-for="opt in ${c.fieldName}Options"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
</#if>
        </el-select>
<#else>
        <el-input v-model="form.${c.fieldName}" :placeholder="t('common.enterPlaceholder', { field: t('f.${c.fieldName}') })" />
</#if>
      </el-form-item>
</#list>
    </el-form>
    <template #footer>
      <el-button @click="close">{{ t("common.cancel") }}</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">{{ t("common.save") }}</el-button>
    </template>
  </el-drawer>
</template>

<style lang="scss" scoped>
.sr-${resourceName}-form__full {
  width: 100%;
}
</style>
