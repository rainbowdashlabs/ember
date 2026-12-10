/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {ChangeSubject, ClaimAction, ClaimDirection, type ClaimPaymentLine, type ClaimView} from '@/api/generated/schema'
import IconButton from '@/components/button/IconButton.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Popover from '@/components/feedback/Popover.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import {formatCents} from '@/components/finance/money'
import PayClaimDialog from '@/components/finance/PayClaimDialog.vue'
import ChangeHistory from '@/components/finance/ChangeHistory.vue'
import {opensPartyFinances, partyFinanceHref} from '@/components/finance/party/partyRef'
import {useSession} from '@/composables/useSession'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {formatDate} from '@/util/format'

/**
 * Open items of one account in one list, whoever owns them: invoices, dues and the dues a partner station collects
 * on the account. Each row shows what kind it is, who owes or is owed, what it is for, the amount and what is still
 * open, the due date, and a mark while paid in part. Its payments open beside it, each with its day, booking and
 * amount; the item is paid from the row, in part or in full, and a single payment taken back after a question, each
 * where the server marks it as the reader's to do. On the station's own books the name of whoever owes or is owed leads
 * to their finances, and what the item is for to its owner. Paying and taking back go through the item's owner, so dues and invoices do what they do on
 * their own pages. On the station's own books each item shows its history.
 */
const props = withDefaults(defineProps<{
  claims: readonly ClaimView[]
  /** The station's day, which payments are booked on unless another is chosen. */
  today: string
  onChanged: () => Promise<void> | void
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
}>(), {source: () => localFinanceSource()})

const {t} = useI18n()
const {sessionInfo} = useSession()
const paying = ref<ClaimView | null>(null)
const payOpen = ref(false)

function openCents(claim: ClaimView): number {
  return Math.max(0, claim.amountCents - claim.paidCents)
}

function ownerHref(claim: ClaimView): string | null {
  if (claim.invoiceId !== null) return props.source.invoiceHref(claim.invoiceId)
  if (claim.duesPlanId !== null && props.source.partner === null) return `/station/finance/dues/${claim.duesPlanId}`
  return null
}

/**
 * Where the finances of the member or address book entry of an item are, on the station's own books only and for a
 * reader who opens them.
 */
function partyHref(claim: ClaimView): string | null {
  if (props.source.partner !== null || !claim.partyName || !opensPartyFinances(sessionInfo.value?.finance)) return null
  return partyFinanceHref(claim.memberId, claim.counterpartyId)
}

function pay(claim: ClaimView) {
  paying.value = claim
  payOpen.value = true
}

const {show: undoOpen, request: requestUndo, confirm: confirmUndo, failure} = useConfirmAction<{claim: ClaimView, payment: ClaimPaymentLine}>({
  onConfirm: ({claim, payment}) => props.source.undoClaimPayment(claim.accountId ?? 0, claim.claimId, payment.bookingId),
  onSuccess: () => props.onChanged(),
})
</script>

<template>
  <div class="space-y-2">
    <FailureAlert :failure="failure"/>
    <ul class="divide-y divide-(--border)">
      <li v-for="claim in claims" :key="claim.claimId" class="flex flex-wrap items-center justify-between gap-2 py-2"
          :data-testid="`finance-claim-${claim.claimId}`">
        <div class="flex min-w-0 flex-wrap items-center gap-2">
          <SecondaryBadge :data-testid="`finance-claim-kind-${claim.claimId}`">{{ t(`finance.claims.kind.${claim.kind}`) }}</SecondaryBadge>
          <AppLink v-if="partyHref(claim)" :href="partyHref(claim) ?? ''" :data-testid="`finance-claim-party-${claim.claimId}`">{{ claim.partyName }}</AppLink>
          <AppLink v-else-if="ownerHref(claim)" :href="ownerHref(claim) ?? ''">{{ claim.partyName || claim.label }}</AppLink>
          <span v-else>{{ claim.partyName || claim.label }}</span>
          <template v-if="claim.partyName && claim.label">
            <AppLink v-if="partyHref(claim) && ownerHref(claim)" :href="ownerHref(claim) ?? ''" class="text-sm">{{ claim.label }}</AppLink>
            <MutedText v-else tag="span" size="sm">{{ claim.label }}</MutedText>
          </template>
          <MutedText v-if="claim.dueOn" tag="span" size="sm" :class="claim.dueOn < today ? 'font-semibold text-error' : ''">
            {{ t('finance.invoices.dueOn', {date: formatDate(claim.dueOn)}) }}
          </MutedText>
        </div>
        <div class="flex items-center gap-1">
          <span class="font-mono" :class="claim.direction === ClaimDirection.PAYABLE ? 'text-error' : 'text-success'"
                :data-testid="`finance-claim-open-${claim.claimId}`">
            {{ claim.paidCents > 0 ? t('finance.payment.amountOpen', {amount: formatCents(claim.amountCents), open: formatCents(openCents(claim))}) : formatCents(claim.amountCents) }}
          </span>
          <Popover v-if="claim.payments.length > 0" :label="t('finance.claims.payments')" role="dialog" panel-class="p-3 min-w-64">
            <template #trigger="{toggle, triggerAttrs}">
              <IconButton v-bind="triggerAttrs" :icon="['fas', 'list']" :label="t('finance.claims.payments')"
                          :data-testid="`finance-claim-payments-${claim.claimId}`" @click="toggle"/>
            </template>
            <ul class="space-y-1">
              <li v-for="payment in claim.payments" :key="payment.bookingId" class="flex items-center justify-between gap-3"
                  :data-testid="`finance-claim-payment-${payment.bookingId}`">
                <span>{{ formatDate(payment.bookedOn) }} · {{ t('finance.payment.bookingNumber', {number: payment.reference}) }}</span>
                <span class="flex items-center gap-1">
                  <span class="font-mono">{{ formatCents(payment.amountCents) }}</span>
                  <IconButton v-if="payment.actions.includes(ClaimAction.UNDO)" :icon="['fas', 'rotate-left']" :label="t('finance.payment.undo')"
                              :data-testid="`finance-claim-undo-${payment.bookingId}`" @click="requestUndo({claim, payment})"/>
                </span>
              </li>
            </ul>
          </Popover>
          <ChangeHistory v-if="source.partner === null" :subject="ChangeSubject.CLAIM" :subject-id="claim.claimId"/>
          <IconButton v-if="claim.actions.includes(ClaimAction.PAY)" :icon="['fas', 'money-bill-wave']" :label="t('finance.payment.pay')"
                      :data-testid="`finance-claim-pay-${claim.claimId}`" @click="pay(claim)"/>
        </div>
      </li>
    </ul>
    <PayClaimDialog v-if="paying && paying.accountId !== null" v-model="payOpen" :account-id="paying.accountId" :claim-id="paying.claimId"
                    :open-cents="openCents(paying)" :partly-paid="paying.paidCents > 0" :purpose="paying.purpose"
                    :summary="`${paying.partyName} · ${paying.label}`" :today="today" :on-paid="onChanged" :source="source"/>
    <ConfirmDeleteModal v-model="undoOpen" :message="t('finance.payment.undoConfirm')" :confirm-label="t('finance.payment.undo')"
                        confirm-test-id="finance-claim-undo-confirm" @confirm="confirmUndo"/>
  </div>
</template>
