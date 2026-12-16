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
 * days it covers. It stops going back at the first year and going on at the last year where one is given.
 * The default slot replaces the name in the middle; the slot receives the year's name.
 */
const year = defineModel<number>({required: true})

const props = withDefaults(defineProps<{
  startMonth: number
  /** The first day of the year shown and the first day after it, where already known. */
  span?: {start: string, end: string} | null
  /** The earliest year there is anything to show for, which the stepper does not go back past. */
  firstYear?: number | null
  /** The latest year the stepper goes on to. */
  lastYear?: number | null
  /** The label of the button back, where it differs from the plain financial year one. */
  previousLabel?: string
  /** The label of the button on, where it differs from the plain financial year one. */
  nextLabel?: string
  /** The test id the two step buttons and the name are prefixed with. */
  testIdPrefix?: string
}>(), {span: null, firstYear: null, lastYear: null, previousLabel: undefined, nextLabel: undefined, testIdPrefix: 'finance-year'})

const {t} = useI18n()
const label = computed(() => financialYearLabel(year.value, props.startMonth))
const days = computed(() => props.span ? {first: formatDate(props.span.start), last: formatDate(shiftIsoDate(props.span.end, -1))} : null)
</script>

<template>
  <div class="flex items-center gap-2">
    <IconButton :icon="['fas', 'chevron-left']" :label="previousLabel ?? t('finance.year.previous')"
                :disabled="firstYear !== null && year <= firstYear" :data-testid="`${testIdPrefix}-previous`" @click="year--"/>
    <slot :label="label">
      <div class="min-w-40 text-center">
        <p class="font-semibold" :data-testid="`${testIdPrefix}-label`">{{ t('finance.year.label', {year: label}) }}</p>
        <MutedText v-if="days" tag="p" size="sm">{{ t('finance.year.days', days) }}</MutedText>
      </div>
    </slot>
    <IconButton :icon="['fas', 'chevron-right']" :label="nextLabel ?? t('finance.year.next')"
                :disabled="lastYear !== null && year >= lastYear" :data-testid="`${testIdPrefix}-next`" @click="year++"/>
  </div>
</template>
