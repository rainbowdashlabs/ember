/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import WikiDocumentPicker from '@/components/agent/WikiDocumentPicker.vue'
import type { PickedDocument } from '@/components/agent/pickedDocuments'
import ConventionDefaultButton from './ConventionDefaultButton.vue'

/** What the wiki writer reads before it searches: picked documents, and the convention document with the rules. */
defineProps<{
  /** Shows the picked documents without a way to search or change them, as a sample does. */
  disabled?: boolean
  /** Whether the reader may save the picked convention as the station's preselection. */
  canSetDefault?: boolean
}>()

const documents = defineModel<PickedDocument[]>('documents', { required: true })
const convention = defineModel<PickedDocument[]>('convention', { required: true })

const { t } = useI18n()
</script>

<template>
  <div class="space-y-4">
    <div class="space-y-1">
      <FieldLabel>{{ t('agent.start.documents') }}</FieldLabel>
      <FieldHint>{{ t('agent.start.documentsHint') }}</FieldHint>
      <WikiDocumentPicker v-model="documents" :disabled="disabled" />
    </div>
    <div class="space-y-1">
      <FieldLabel>{{ t('agent.wiki.convention') }}</FieldLabel>
      <FieldHint>{{ t('agent.wiki.conventionHint') }}</FieldHint>
      <WikiDocumentPicker v-model="convention" single :disabled="disabled" />
      <ConventionDefaultButton v-if="canSetDefault && !disabled" :convention-ref="convention[0]?.ref ?? null" />
    </div>
  </div>
</template>
