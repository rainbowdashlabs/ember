/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import {formatDate} from '@/util/format'
import {lineVerdict, type KnownDay, type ListLine, type LineVerdict} from './listAvailability'

/** How every line of a list stands on one day: enough, only up to a number, or closed for the whole day. */
const props = defineProps<{
  day: string
  known: KnownDay | undefined
  lines: ListLine[]
  /** Whether the days are being asked for, so a line not known yet reads as being checked. */
  checking: boolean
}>()

const {t} = useI18n()

const VERDICT_CLASS: Record<LineVerdict['kind'], string> = {
  enough: 'text-success',
  short: 'text-error',
  unknown: 'text-(--text-muted)',
}

function verdictText(verdict: LineVerdict): string {
  if (verdict.kind === 'enough') return t('lendingCalendar.enough')
  if (verdict.kind === 'short') return t('lendingCalendar.upTo', {count: verdict.upTo})
  return props.checking ? t('lendingCalendar.checking') : t('lendingCalendar.listState.unknown')
}

function verdictOf(line: ListLine): LineVerdict {
  return lineVerdict(props.known, line)
}
</script>

<template>
  <div class="space-y-1 rounded-theme border border-(--border) p-3" data-testid="lending-list-day">
    <p class="font-medium">{{ t('lendingCalendar.dayPanelTitle', {day: formatDate(day)}) }}</p>
    <MutedText v-if="known?.closed" tag="p">{{ t('lendingCalendar.dayClosed') }}</MutedText>
    <ul v-else class="space-y-1 text-sm">
      <li v-for="line in lines" :key="line.target" class="flex flex-wrap justify-between gap-2" data-testid="lending-list-day-line">
        <span>{{ line.quantity }}× {{ line.name }}</span>
        <span class="font-medium" :class="VERDICT_CLASS[verdictOf(line).kind]">{{ verdictText(verdictOf(line)) }}</span>
      </li>
    </ul>
  </div>
</template>
