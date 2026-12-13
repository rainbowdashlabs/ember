/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {StationPermission, TemplateFinanceKind, type DocumentTemplateResponse} from '@/api/generated/schema'
import {libraryKeyOf, loadLibraryEntry} from '@/api/templateLibrary'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {usePermissions} from '@/composables/usePermissions'
import {showToast} from '@/util/toast'

/**
 * Loads the template library's entry of one kind as a new template of the station, where a screen needs a template
 * of that kind and the station has none yet. Shown only to whoever may load it: an editor of templates, and for an
 * invoice or a donation receipt only whoever also sets up the finances.
 */
const props = defineProps<{
  kind: TemplateFinanceKind
}>()

const emit = defineEmits<{
  loaded: [template: DocumentTemplateResponse]
}>()

const {t} = useI18n()
const {hasPermission} = usePermissions()

const key = computed(() => libraryKeyOf(props.kind))
const allowed = computed(() => key.value !== null
  && hasPermission(StationPermission.DOCUMENT_TEMPLATE_EDIT)
  && (props.kind === TemplateFinanceKind.RENTAL_AGREEMENT || hasPermission(StationPermission.FINANCE_MANAGER)))

const {run, running, failure} = useAsyncAction(async () => {
  if (key.value === null) return
  const template = await loadLibraryEntry(key.value)
  showToast(t('templateLibrary.loaded', {name: template.name}), 'success')
  emit('loaded', template)
})
</script>

<template>
  <div v-if="allowed" class="space-y-2">
    <SecondaryButton :icon="['fas', 'book']" :disabled="running" data-testid="library-load-kind" @click="run()">
      {{ t('templateLibrary.loadKind') }}
    </SecondaryButton>
    <FailureAlert :failure="failure"/>
  </div>
</template>
