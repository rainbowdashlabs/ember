/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import YearStepper from './YearStepper.vue'

/**
 * Steps the budget plan from one financial year to the next, named as the station writes its years (2026, or
 * 2026/27 where the year starts later than January). The plan reaches from 2000 up to ten years ahead of the year
 * running today, as the server accepts.
 */
const year = defineModel<number>({required: true})

defineProps<{
  /** The financial year running today. */
  current: number
  /** The month the station's financial year starts in. */
  startMonth: number
}>()

const {t} = useI18n()
</script>

<template>
  <YearStepper v-model="year" :start-month="startMonth" :first-year="2000" :last-year="current + 10"
               :previous-label="t('finance.budgets.previousYear')" :next-label="t('finance.budgets.nextYear')"
               test-id-prefix="finance-budget-year" data-testid="finance-budget-year-switcher">
    <template #default="{label}">
      <SubHeader data-testid="finance-budget-year-shown">{{ t('finance.budgets.yearTitle', {year: label}) }}</SubHeader>
    </template>
  </YearStepper>
</template>
