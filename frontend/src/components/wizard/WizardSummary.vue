/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import LinkButton from '@/components/button/LinkButton.vue'
import MutedText from '@/components/typography/MutedText.vue'

/** One answer on the summary, and the step it was given on. */
export interface WizardSummaryRow {
  stepId: string
  /** Names the row where a step gives more than one answer; the step's id where it is left out. */
  id?: string
  label: string
  /** The answer as it reads, or null where nothing was given. */
  value: string | null
}

/**
 * Every answer of a wizard before the thing is created, each with a way back to the step that asked it.
 *
 * <p>A plain answer is given as text. An answer the editor already has a display for (an audience, a
 * deadline, a field value) goes into the slot `value-<row id>` instead, so the summary shows it the way the editor
 * does rather than through a text written again for the wizard.
 */
defineProps<{
  rows: WizardSummaryRow[]
}>()

const emit = defineEmits<{
  edit: [stepId: string]
}>()

const {t} = useI18n()
</script>

<template>
  <dl class="divide-y divide-(--border) rounded-lg border border-(--border)" data-testid="wizard-summary">
    <div
        v-for="row in rows"
        :key="row.id ?? row.stepId"
        class="grid grid-cols-1 gap-1 px-4 py-3 sm:grid-cols-[12rem_1fr_auto] sm:items-baseline sm:gap-4"
        :data-testid="`wizard-summary-${row.id ?? row.stepId}`"
    >
      <dt class="text-sm font-medium">{{ row.label }}</dt>
      <dd class="whitespace-pre-line break-words">
        <slot :name="`value-${row.id ?? row.stepId}`" :row="row">
          <template v-if="row.value">{{ row.value }}</template>
          <MutedText v-else size="sm">{{ t('wizard.summary.empty') }}</MutedText>
        </slot>
      </dd>
      <dd>
        <LinkButton :aria-label="t('wizard.summary.editStep', {step: row.label})" @click="emit('edit', row.stepId)">
          {{ t('wizard.summary.edit') }}
        </LinkButton>
      </dd>
    </div>
  </dl>
</template>
