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
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import type {FinanceCategory, FinanceFund, FinanceStatementLineView, FinanceExpectedPayment, StatementClaim} from '@/api/generated/schema'
import {formatIban} from '@/components/finance/iban'
import {formatCents} from '@/components/finance/money'
import {choiceComplete, type StatementChoice} from '@/components/finance/statements'
import {formatDate} from '@/util/format'
import StatementLineChoice from './StatementLineChoice.vue'

/**
 * One line of a statement as the bank lists it: the day, who paid or was paid, the purpose and the amount. An open
 * line offers what becomes of it and marks a choice that still lacks something; a confirmed one shows what became
 * of it. A line booked on import because it carries the reference of dues is marked so and can be taken back.
 */
const choice = defineModel<StatementChoice | undefined>()

const props = defineProps<{
  view: FinanceStatementLineView
  categories: readonly FinanceCategory[]
  /** The open claims of the statement's account the reader may pay with a line. */
  claims: readonly StatementClaim[]
  /** The claims other lines of the review already pay. */
  takenClaims?: readonly number[]
  /** The open payments partner stations expect on the statement's account. */
  expected?: readonly FinanceExpectedPayment[]
  /** The funds of the statement's account. */
  funds?: readonly FinanceFund[]
  /** Whether a payment is being taken back, which disables the button. */
  undoing?: boolean
  /** Whether a line that paid what a partner station expects can be taken back here, which only the keeping station does. */
  undoesExpected?: boolean
}>()

const emit = defineEmits<{
  undo: [view: FinanceStatementLineView]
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
    <div v-if="line.outcome" class="flex flex-wrap items-center gap-2">
      <SuccessBadge :data-testid="`finance-statement-outcome-${line.id}`">{{ t(`finance.statements.outcome.${line.outcome}`) }}</SuccessBadge>
      <InfoBadge v-if="line.byReference" :data-testid="`finance-statement-by-reference-${line.id}`">{{ t('finance.statements.byReference') }}</InfoBadge>
      <SecondaryButton v-if="line.byReference && line.bookingId !== null && (view.duesEntryId !== null || (undoesExpected && view.expectedId !== null))" :icon="['fas', 'rotate-left']"
                       :disabled="undoing" :data-testid="`finance-statement-undo-${line.id}`" @click="emit('undo', view)">
        {{ t('finance.statements.undo') }}
      </SecondaryButton>
    </div>
    <template v-else-if="choice">
      <StatementLineChoice v-model="editable" :view="view" :categories="categories" :claims="claims" :taken-claims="takenClaims ?? []" :expected="expected ?? []" :funds="funds"/>
      <SecondaryBadge v-if="!choiceComplete(choice)" :data-testid="`finance-statement-incomplete-${line.id}`">
        {{ t('finance.statements.incomplete') }}
      </SecondaryBadge>
    </template>
  </NeutralContainer>
</template>
