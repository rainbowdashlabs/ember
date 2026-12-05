/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {formatDate, shiftIsoDate} from '@/util/format'
import {financialYearLabel} from './financialYear'

/**
 * Steps from one financial year to the one before or after, showing its name and, once known, the
 * days it covers. It stops going back at the first year where one is given.
 */
const year = defineModel<number>({required: true})

const props = defineProps<{
  startMonth: number
  /** The first day of the year shown and the first day after it, where already known. */
  span?: {start: string, end: string} | null
  /** The earliest year there is anything to show for, which the stepper does not go back past. */
  firstYear?: number | null
}>()

const {t} = useI18n()
const label = computed(() => financialYearLabel(year.value, props.startMonth))
const days = computed(() => props.span ? {first: formatDate(props.span.start), last: formatDate(shiftIsoDate(props.span.end, -1))} : null)
</script>

<template>
  <div class="flex items-center gap-2">
    <IconButton :icon="['fas', 'chevron-left']" :label="t('finance.year.previous')" :disabled="firstYear != null && year <= firstYear"
                data-testid="finance-year-previous" @click="year--"/>
    <div class="min-w-40 text-center">
      <p class="font-semibold" data-testid="finance-year-label">{{ t('finance.year.label', {year: label}) }}</p>
      <MutedText v-if="days" tag="p" size="sm">{{ t('finance.year.days', days) }}</MutedText>
    </div>
    <IconButton :icon="['fas', 'chevron-right']" :label="t('finance.year.next')" data-testid="finance-year-next" @click="year++"/>
  </div>
</template>
