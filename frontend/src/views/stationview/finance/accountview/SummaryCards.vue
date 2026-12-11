/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import type {AccountSummary} from '@/api/generated/schema'
import {formatCents} from '@/components/finance/money'

/**
 * What an account held and took in a financial year: what it held at the start, what came in, what
 * went out, what was moved between accounts, what it held at the end, and what it holds now after
 * every booking. A closed year is marked as such.
 */
const props = defineProps<{
  summary: AccountSummary
}>()

const {t} = useI18n()
const cards = computed(() => [
  {key: 'opening', label: t('finance.summary.opening'), cents: props.summary.openingCents},
  {key: 'income', label: t('finance.summary.income'), cents: props.summary.incomeCents},
  {key: 'expense', label: t('finance.summary.expense'), cents: -props.summary.expenseCents},
  {key: 'transfer', label: t('finance.summary.transfer'), cents: props.summary.transferCents},
  {key: 'closing', label: t('finance.summary.closing'), cents: props.summary.closingCents},
  {key: 'balance', label: t('finance.summary.balance'), cents: props.summary.balanceCents},
])
</script>

<template>
  <div class="space-y-2">
    <SecondaryBadge v-if="summary.closed" data-testid="finance-summary-closed">{{ t('finance.summary.closed') }}</SecondaryBadge>
    <div class="grid grid-cols-2 gap-2 sm:grid-cols-3 lg:grid-cols-6">
      <NeutralContainer v-for="card in cards" :key="card.key" class="space-y-1" :data-testid="`finance-summary-${card.key}`">
        <MutedText tag="p" size="sm">{{ card.label }}</MutedText>
        <p class="font-mono font-semibold" :class="card.cents < 0 ? 'text-error' : ''">{{ formatCents(card.cents) }}</p>
      </NeutralContainer>
    </div>
  </div>
</template>
