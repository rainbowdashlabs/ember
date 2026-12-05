/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {financialYearLabel} from './financialYear'

/**
 * Steps the budget plan from one financial year to the next, named as the station writes its years (2026, or
 * 2026/27 where the year starts later than January). The plan reaches from 2000 up to ten years ahead of the year
 * running today, as the server accepts.
 */
const year = defineModel<number>({required: true})

const props = defineProps<{
  /** The financial year running today. */
  current: number
  /** The month the station's financial year starts in. */
  startMonth: number
}>()

const {t} = useI18n()
const label = computed(() => financialYearLabel(year.value, props.startMonth))
</script>

<template>
  <div class="flex items-center gap-2" data-testid="finance-budget-year-switcher">
    <IconButton :icon="['fas', 'chevron-left']" :label="t('finance.budgets.previousYear')" :disabled="year <= 2000"
                data-testid="finance-budget-year-previous" @click="year -= 1"/>
    <SubHeader data-testid="finance-budget-year-shown">{{ t('finance.budgets.yearTitle', {year: label}) }}</SubHeader>
    <IconButton :icon="['fas', 'chevron-right']" :label="t('finance.budgets.nextYear')" :disabled="year >= current + 10"
                data-testid="finance-budget-year-next" @click="year += 1"/>
  </div>
</template>
