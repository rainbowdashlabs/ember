/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import BareButton from '@/components/button/BareButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import BulletList from '@/components/typography/BulletList.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import * as loanApi from '@/api/loanCharges'
import type {LoanInvoiceView} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {downloadAuthed} from '@/util/downloadAuthed'
import {describeFailure, type Failure} from '@/util/failure'
import {formatCents} from '@/util/price'

/**
 * The invoice of a loan to a guest or a member: issuing it from the charges through the finances, mailing it,
 * opening it and the earlier ones, and whether it is paid, as the finances keep it. Every lending manager does all
 * of that, whether they keep the books of the fund or not; what still keeps it from being issued is listed.
 */
const props = defineProps<{
  requestId: number
}>()

const emit = defineEmits<{
  issued: []
}>()

const {t} = useI18n()
const view = ref<LoanInvoiceView | null>(null)
const actionFailure = ref<Failure | null>(null)

const {loading, failure} = useAsyncLoader(async (isCurrent) => {
  const read = await loanApi.getLoanInvoice(props.requestId)
  if (isCurrent()) view.value = read
})

/** Where the current invoice stands, in the words of the loan page. */
const standing = computed(() => {
  const invoice = view.value?.invoice
  if (!invoice) return ''
  const state = invoice.state
  if (!state) return t('loanInvoice.deleted')
  if (state.state === 'SETTLED') return t('loanInvoice.paid')
  if (state.state === 'RELEASED') return t('loanInvoice.released')
  if (state.paidCents > 0) return t('loanInvoice.partlyPaid', {open: formatCents(state.openCents)})
  return t('loanInvoice.open', {open: formatCents(state.openCents)})
})

/** The earlier invoices, each marked as cancelled or deleted. */
const earlierText = computed(() => (view.value?.earlier ?? [])
  .map(earlier => t(earlier.deleted ? 'loanInvoice.earlierDeleted' : 'loanInvoice.earlierCancelled', {reference: earlier.reference}))
  .join(', '))

async function act(call: () => Promise<LoanInvoiceView>, issuing: boolean) {
  actionFailure.value = null
  try {
    view.value = await call()
    if (issuing) emit('issued')
  } catch (e) {
    actionFailure.value = describeFailure(e, t)
    throw e
  }
}

function issue() {
  return act(() => loanApi.issueLoanInvoice(props.requestId), true)
}

function send() {
  return act(() => loanApi.sendLoanInvoice(props.requestId), false)
}

const {run: open, failure: openFailure} = useAsyncAction(async (reference?: string) => {
  await downloadAuthed(loanApi.loanInvoiceFileUrl(props.requestId, reference))
})
</script>

<template>
  <NeutralContainer class="mb-4 space-y-3" data-testid="loan-invoice">
    <SubHeader>{{ t('loanInvoice.title') }}</SubHeader>
    <AsyncSection :loading="loading" :failure="failure">
      <div v-if="view" class="space-y-3">
        <p v-if="view.invoice" data-testid="loan-invoice-current">
          {{ view.invoice.state
            ? t('loanInvoice.current', {reference: view.invoice.reference, amount: formatCents(view.invoice.state.amountCents)})
            : t('loanInvoice.currentWithoutAmount', {reference: view.invoice.reference}) }}
          <span class="font-medium" data-testid="loan-invoice-standing">{{ standing }}</span>
        </p>
        <MutedText v-else-if="view.missing.length === 0" tag="p">{{ t('loanInvoice.ready') }}</MutedText>
        <template v-if="!view.invoice && view.missing.length > 0">
          <MutedText tag="p">{{ t('loanInvoice.missingTitle') }}</MutedText>
          <BulletList data-testid="loan-invoice-missing">
            <li v-for="missing in view.missing" :key="missing">{{ t(`loanInvoice.missing.${missing}`) }}</li>
          </BulletList>
        </template>
        <MutedText v-if="view.earlier.length > 0" tag="p" data-testid="loan-invoice-earlier">
          {{ t('loanInvoice.earlier', {references: earlierText}) }}
        </MutedText>
        <ul v-if="view.earlier.some(earlier => !earlier.deleted)" class="flex flex-wrap gap-2" data-testid="loan-invoice-earlier-files">
          <li v-for="earlier in view.earlier.filter(candidate => !candidate.deleted)" :key="earlier.reference">
            <BareButton class="text-sm text-primary underline" @click="open(earlier.reference)">
              {{ t('loanInvoice.openEarlier', {reference: earlier.reference}) }}
            </BareButton>
          </li>
        </ul>
        <FailureAlert :failure="actionFailure ?? openFailure"/>
        <ButtonRow align="end">
          <SecondaryButton v-if="view.invoice?.state" :icon="['fas', 'download']" data-testid="loan-invoice-open"
                           @click="open()">
            {{ t('loanInvoice.openFile') }}
          </SecondaryButton>
          <SaveButton v-if="view.canSend" key="send" :action="send" data-testid="loan-invoice-send">
            {{ t('loanInvoice.send') }}
          </SaveButton>
          <SaveButton v-if="view.canIssue" key="issue" :action="issue" data-testid="loan-invoice-issue">
            {{ t('loanInvoice.issue') }}
          </SaveButton>
        </ButtonRow>
      </div>
    </AsyncSection>
  </NeutralContainer>
</template>
