/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {ChangeSubject, FinanceChange} from '@/api/generated/schema'
import {listChangeHistory} from '@/api/financeChanges'
import IconButton from '@/components/button/IconButton.vue'
import Popover from '@/components/feedback/Popover.vue'
import MutedText from '@/components/typography/MutedText.vue'
import ChangeFields from '@/components/finance/ChangeFields.vue'
import {useChangeText} from '@/components/finance/changes'

/**
 * The history of one thing behind a button: who changed what on it and when, the latest first, each with the fields
 * it changed. Read when opened, so a list of many rows asks for none of it until one is opened; a failed read is
 * tried again on the next opening.
 */
const props = defineProps<{
  subject: ChangeSubject
  subjectId: number
}>()

const {t} = useI18n()
const {line, byline} = useChangeText()
const entries = ref<FinanceChange[] | null>(null)
const failed = ref(false)

async function open(toggle: () => void): Promise<void> {
  toggle()
  if (entries.value !== null && !failed.value) return
  failed.value = false
  entries.value = null
  try {
    entries.value = await listChangeHistory(props.subject, props.subjectId)
  } catch {
    failed.value = true
    entries.value = []
  }
}
</script>

<template>
  <Popover :label="t('finance.changes.history')" role="dialog" panel-class="p-3 w-80 max-w-[90vw]"
           :test-id="`finance-history-${subject}-${subjectId}`">
    <template #trigger="{toggle, triggerAttrs}">
      <IconButton v-bind="triggerAttrs" :icon="['fas', 'clock-rotate-left']" :label="t('finance.changes.history')"
                  :data-testid="`finance-history-${subject}-${subjectId}-trigger`" @click="open(toggle)"/>
    </template>
    <MutedText v-if="entries === null" tag="p" size="sm">{{ t('common.loading') }}</MutedText>
    <MutedText v-else-if="failed" tag="p" size="sm">{{ t('finance.changes.failed') }}</MutedText>
    <MutedText v-else-if="entries.length === 0" tag="p" size="sm">{{ t('finance.changes.none') }}</MutedText>
    <ul v-else class="max-h-96 space-y-2 overflow-y-auto">
      <li v-for="entry in entries" :key="`${entry.subject}-${entry.action}-${entry.id}`" class="space-y-0.5"
          :data-testid="`finance-history-entry-${entry.subject}-${entry.id}`">
        <p class="text-sm">{{ line(entry) }}</p>
        <MutedText tag="p" size="sm">{{ byline(entry) }}</MutedText>
        <ChangeFields :entry="entry"/>
      </li>
    </ul>
  </Popover>
</template>
