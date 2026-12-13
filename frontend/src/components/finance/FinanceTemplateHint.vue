/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import Alert from '@/components/feedback/Alert.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import MutedText from '@/components/typography/MutedText.vue'
import LibraryLoadButton from '@/components/documents/LibraryLoadButton.vue'
import {StationPermission, type FinanceTemplateInUse, type TemplateFinanceKind} from '@/api/generated/schema'
import {financeTemplatesInUse} from '@/api/documentTemplates'
import {usePermissions} from '@/composables/usePermissions'

/**
 * The template a finance document of a kind is drawn from. The station keeps one template in use per kind and every
 * document of that kind takes it, so nothing is picked: the line shows which one it is, or up front that there is
 * none yet, with a link to the templates and, for whoever sets up the finances, the library's template of the kind
 * to load at once. Only whoever writes templates may read which ones are in use; for anybody
 * else nothing shows here, and a missing template comes back as the refusal when issuing.
 */
const props = defineProps<{
  kind: TemplateFinanceKind
}>()

const emit = defineEmits<{
  /** Whether the kind has no template in use, as far as the reader may know. */
  missing: [missing: boolean]
}>()

const {t} = useI18n()
const {hasPermission} = usePermissions()
const inUse = ref<FinanceTemplateInUse[] | null>(null)
const template = computed(() => inUse.value?.find(entry => entry.kind === props.kind) ?? null)

async function read() {
  inUse.value = await financeTemplatesInUse().catch(() => null)
  emit('missing', inUse.value !== null && template.value === null)
}

onMounted(async () => {
  if (!hasPermission(StationPermission.DOCUMENT_TEMPLATE_EDIT)) return
  await read()
})
</script>

<template>
  <MutedText v-if="template" tag="p" size="sm" data-testid="finance-document-template">
    {{ t('finance.documents.templateInUse', {name: template.name}) }}
  </MutedText>
  <Alert v-else-if="inUse" variant="error" data-testid="finance-document-no-template">
    <p>{{ t(`finance.documents.noTemplate.${kind}`) }}</p>
    <AppLink href="/org/documents/templates" :icon="['fas', 'arrow-right']">{{ t('finance.documents.toTemplates') }}</AppLink>
    <LibraryLoadButton :kind="kind" class="mt-2" @loaded="read"/>
  </Alert>
</template>
