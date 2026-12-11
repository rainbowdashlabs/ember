/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {BudgetMatch} from '@/api/generated/schema'
import {matchBudget} from '@/api/finance'
import AppIcon from '@/components/display/AppIcon.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {financialYearLabel} from '@/components/finance/financialYear'

/**
 * The budget an invoice's payment counts against, by its account and fund, its category and the day it is or would be
 * paid, or that none fits. Nothing shows until an account and a category are chosen. Where the reader may not
 * read that budget, the nearest one above it they read is named.
 */
const props = defineProps<{
  accountId: number | null
  /** The fund of the account, its first fund when left out. */
  fundId?: number | null
  categoryId: number | null
  /** The day the payment is or would be booked, as an ISO date. */
  day: string
  /** The month the station's financial years start in, which labels the budget's year. */
  startMonth: number
}>()

const {t} = useI18n()
const match = ref<BudgetMatch | null>(null)
const known = ref(false)

watch(() => [props.accountId, props.categoryId, props.day, props.fundId ?? null] as const, async ([accountId, categoryId, day, fundId]) => {
  known.value = false
  match.value = null
  if (accountId === null || categoryId === null || day === '') return
  const found = await matchBudget(accountId, categoryId, day, fundId).catch(() => null)
  if (props.accountId !== accountId || props.categoryId !== categoryId || props.day !== day || (props.fundId ?? null) !== fundId) return
  match.value = found?.budget ?? null
  known.value = found !== null
}, {immediate: true})
</script>

<template>
  <p v-if="known" class="flex items-center gap-2 text-sm" data-testid="finance-invoice-budget">
    <AppIcon :icon="['fas', 'wallet']" class="text-(--text-muted)"/>
    <span v-if="match">{{ t('finance.invoices.budget', {name: match.name ?? match.categoryName, year: financialYearLabel(match.year, startMonth)}) }}</span>
    <MutedText v-else tag="span">{{ t('finance.invoices.noBudget') }}</MutedText>
  </p>
</template>
