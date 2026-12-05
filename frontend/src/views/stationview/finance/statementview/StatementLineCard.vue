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
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import type {FinanceCategory, FinanceDuesEntry, FinanceInvoice, FinanceStatementLineView} from '@/api/generated/schema'
import {formatIban} from '@/components/finance/accounts'
import {formatCents} from '@/components/finance/money'
import {choiceComplete, type StatementChoice} from '@/components/finance/statements'
import {formatDate} from '@/util/format'
import StatementLineChoice from './StatementLineChoice.vue'

/**
 * One line of a statement as the bank lists it: the day, who paid or was paid, the purpose and the amount. An open
 * line offers what becomes of it and marks a choice that still lacks something; a confirmed one shows what became
 * of it.
 */
const choice = defineModel<StatementChoice | undefined>()

const props = defineProps<{
  view: FinanceStatementLineView
  categories: readonly FinanceCategory[]
  invoices: readonly FinanceInvoice[]
  /** The open dues paid into the statement's account. */
  dues: readonly FinanceDuesEntry[]
}>()

const {t} = useI18n()
const line = computed(() => props.view.line)
const editable = computed({
  get: () => choice.value as StatementChoice,
  set: (next: StatementChoice) => { choice.value = next },
})
</script>

<template>
  <NeutralContainer class="space-y-3" :data-testid="`finance-statement-line-${line.id}`">
    <div class="flex flex-wrap items-start justify-between gap-2">
      <div class="min-w-0 space-y-0.5">
        <p class="font-semibold">{{ line.counterpartyName || t('finance.statements.noName') }}</p>
        <MutedText tag="p" size="sm">{{ formatDate(line.bookedOn) }}<template v-if="line.counterpartyIban">, {{ formatIban(line.counterpartyIban) }}</template></MutedText>
        <MutedText v-if="line.purpose" tag="p" size="sm" class="break-words">{{ line.purpose }}</MutedText>
      </div>
      <span class="font-mono font-semibold" :class="line.amountCents < 0 ? 'text-error' : 'text-success'">{{ formatCents(line.amountCents) }}</span>
    </div>
    <SuccessBadge v-if="line.outcome" :data-testid="`finance-statement-outcome-${line.id}`">{{ t(`finance.statements.outcome.${line.outcome}`) }}</SuccessBadge>
    <template v-else-if="choice">
      <StatementLineChoice v-model="editable" :view="view" :categories="categories" :invoices="invoices" :dues="dues"/>
      <SecondaryBadge v-if="!choiceComplete(choice)" :data-testid="`finance-statement-incomplete-${line.id}`">
        {{ t('finance.statements.incomplete') }}
      </SecondaryBadge>
    </template>
  </NeutralContainer>
</template>
