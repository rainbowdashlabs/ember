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
import type {FinanceCategory, FinanceFund, FinanceStatementLineView, StatementClaim} from '@/api/generated/schema'
import {formatIban} from '@/components/finance/iban'
import {formatCents} from '@/components/finance/money'
import {choiceComplete, type StatementChoice} from '@/components/finance/statements'
import {formatDate} from '@/util/format'
import StatementLineChoice from './StatementLineChoice.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'

/**
 * One line of a statement as the bank lists it: the day, who paid or was paid, the purpose and the amount. An open
 * line offers what becomes of it and marks a choice that still lacks something; a confirmed one shows what became
 * of it with links to its booking and to the invoice or dues it paid, marked where it was booked on import because
 * it carries the reference of dues, and its match can be undone.
 */
const choice = defineModel<StatementChoice | undefined>()

const props = defineProps<{
  view: FinanceStatementLineView
  categories: readonly FinanceCategory[]
  /** The open claims of the statement's account the reader may pay with a line. */
  claims: readonly StatementClaim[]
  /** The claims other lines of the review already pay. */
  takenClaims?: readonly number[]
  /** The funds of the statement's account. */
  funds?: readonly FinanceFund[]
  /** Whether a match is being undone, which disables the button. */
  unmatching?: boolean
  /** Where the finances come from, for the links of a confirmed line; the station's own where left out. */
  source?: FinanceSource
}>()

const emit = defineEmits<{
  unmatch: [view: FinanceStatementLineView]
}>()

const {t} = useI18n()
const line = computed(() => props.view.line)
const from = computed(() => props.source ?? localFinanceSource())
const bookingHref = computed(() => {
  const bookingId = line.value.bookingId
  const year = props.view.bookingYear
  return bookingId === null || year === null ? null : from.value.bookingHref(line.value.accountId, year, bookingId)
})
const ownerHref = computed(() => {
  if (props.view.invoiceId !== null) return {href: from.value.invoiceHref(props.view.invoiceId), label: t('finance.statements.toInvoice'), kind: 'invoice'}
  const planHref = props.view.duesPlanId === null ? null : from.value.duesPlanHref(props.view.duesPlanId)
  return planHref === null ? null : {href: planHref, label: t('finance.statements.toDues'), kind: 'dues'}
})
const editable = computed({
  get: () => choice.value as StatementChoice,
  set: (next: StatementChoice) => { choice.value = next },
})
</script>

<template>
  <NeutralContainer :id="`statement-line-${line.id}`" class="space-y-3" :data-testid="`finance-statement-line-${line.id}`">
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
      <AppLink v-if="bookingHref" :href="bookingHref" :icon="['fas', 'book']" :data-testid="`finance-statement-booking-${line.id}`">
        {{ t('finance.statements.toBookingShort') }}
      </AppLink>
      <AppLink v-if="ownerHref" :href="ownerHref.href" :icon="['fas', ownerHref.kind === 'invoice' ? 'file-invoice-dollar' : 'users']"
               :data-testid="`finance-statement-owner-${line.id}`">
        {{ ownerHref.label }}
      </AppLink>
      <SecondaryButton :icon="['fas', 'link-slash']" :disabled="unmatching" :data-testid="`finance-statement-unmatch-${line.id}`"
                       @click="emit('unmatch', view)">
        {{ t('finance.statements.unmatch') }}
      </SecondaryButton>
    </div>
    <template v-else-if="choice">
      <StatementLineChoice v-model="editable" :view="view" :categories="categories" :claims="claims" :taken-claims="takenClaims ?? []" :funds="funds"/>
      <SecondaryBadge v-if="!choiceComplete(choice)" :data-testid="`finance-statement-incomplete-${line.id}`">
        {{ t('finance.statements.incomplete') }}
      </SecondaryBadge>
    </template>
  </NeutralContainer>
</template>
