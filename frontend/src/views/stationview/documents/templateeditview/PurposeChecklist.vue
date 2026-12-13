/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import AppIcon from '@/components/display/AppIcon.vue'
import Alert from '@/components/feedback/Alert.vue'
import type {PurposeRule} from '@/api/generated/schema'
import type {TemplateDraft} from './templateDraft'
import {purposeChecks} from './purposeChecklist'

/**
 * What the purpose of an invoice, a donation receipt or a rental agreement template asks it to print, ticked off
 * while it is written. A template still lacking a piece can be saved, but issues no document and cannot be taken back
 * into use until it prints every piece. Shown for templates with a purpose only.
 */
const props = defineProps<{
  draft: TemplateDraft
  rules: readonly PurposeRule[]
}>()

const {t} = useI18n()

const checks = computed(() => purposeChecks(props.draft, props.rules))
const complete = computed(() => checks.value.every(check => check.printed))
</script>

<template>
  <Alert v-if="checks.length > 0" :variant="complete ? 'success' : 'info'" data-testid="template-purpose-checklist"
         :data-complete="complete">
    <p class="font-medium">
      {{ t(complete ? 'documentTemplates.purpose.complete' : 'documentTemplates.purpose.incomplete',
           {kind: t(`documentTemplates.financeKindName.${draft.financeKind}`)}) }}
    </p>
    <ul class="mt-2 flex flex-wrap gap-x-4 gap-y-1">
      <li v-for="check in checks" :key="check.piece" class="inline-flex items-center gap-1 text-sm"
          :class="check.printed ? 'text-success' : 'text-(--text-muted)'"
          :data-testid="`template-purpose-${check.piece}`" :data-printed="check.printed">
        <AppIcon :icon="['fas', check.printed ? 'check' : 'xmark']" class="h-3 w-3"/>
        {{ t(`documentTemplates.purpose.piece.${check.piece}`) }}
      </li>
    </ul>
  </Alert>
</template>
