/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {
    InvoiceStatus,
    StatementStatus,
    type FinanceCategory,
    type FinanceDuesEntry,
    type FinanceFund,
    type FinanceInvoice,
    type FinanceStatementView,
    type FinanceStatementLineView, type FinanceExpectedPayment,
} from '@/api/generated/schema'
import {localFinanceSource, partnerFinanceSource} from '@/components/finance/financeSource'
import {choiceOf, decisionsOf, type StatementChoice} from '@/components/finance/statements'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import StatementActions from './statementview/StatementActions.vue'
import StatementLineCard from './statementview/StatementLineCard.vue'
import {undoExpectedPayment} from '@/api/finance'

/**
 * The review of a bank statement for the bookkeepers of its account. Every open line starts with what the
 * server suggests and can be changed; confirming books, matches, pays and leaves out every line whose choice is
 * complete, all at once, and lines still lacking something stay for later. A statement none of whose lines is
 * confirmed can be thrown away. A statement of an account a partner station shares is reviewed the same way, at the
 * station keeping it, with its categories, invoices and dues.
 */
const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const statementId = computed(() => Number(route.params.id))
const source = computed(() => route.params.stationUid
  ? partnerFinanceSource(String(route.params.stationUid), String(route.params.accountUid))
  : localFinanceSource())

const view = ref<FinanceStatementView | null>(null)
const categories = ref<FinanceCategory[]>([])
const invoices = ref<FinanceInvoice[]>([])
const dues = ref<FinanceDuesEntry[]>([])
const expected = ref<FinanceExpectedPayment[]>([])
const choices = ref(new Map<number, StatementChoice>())

function take(loaded: FinanceStatementView) {
  view.value = loaded
  const next = new Map<number, StatementChoice>()
  for (const line of loaded.lines) {
    if (line.line.outcome === null) next.set(line.line.id, choices.value.get(line.line.id) ?? choiceOf(line))
  }
  choices.value = next
}

const funds = ref<FinanceFund[]>([])

const {loading, failure} = useAsyncLoader(async () => {
  const from = source.value
  const loaded = await from.statement(statementId.value)
  const accountId = loaded.statement.accountId
  const [loadedCategories, loadedInvoices, loadedDues, loadedFunds, loadedExpected] = await Promise.all([
    from.categories(), from.invoices().catch(() => []), from.openDues(accountId).catch(() => []), from.funds(accountId).catch(() => []),
    from.expectedPayments(accountId).catch(() => []),
  ])
  expected.value = loadedExpected
  categories.value = loadedCategories
  funds.value = loadedFunds
  invoices.value = loadedInvoices.filter(entry => !entry.ownReceipt).map(entry => entry.invoice)
    .filter(invoice => invoice.status === InvoiceStatus.OPEN && invoice.accountId === accountId)
  dues.value = loadedDues.filter(entry => entry.accountId === accountId)
  take(loaded)
})

const decisions = computed(() => view.value ? decisionsOf(view.value.lines, choices.value) : [])
const anyConfirmed = computed(() => view.value?.lines.some(line => line.line.outcome !== null) ?? false)
const done = computed(() => view.value?.statement.status === StatementStatus.DONE)

const {running, failure: confirmFailure, run: confirm} = useAsyncAction(async () => {
  take(await source.value.confirmStatement(statementId.value, decisions.value))
})

const {running: undoing, failure: undoFailure, run: undo} = useAsyncAction(async (line: FinanceStatementLineView) => {
  const bookingId = line.line.bookingId
  if (bookingId === null) return
  if (line.duesEntryId !== null) await source.value.undoDuesPayment(line.duesEntryId, bookingId)
  else if (line.expectedId !== null && source.value.partner === null) await undoExpectedPayment(line.line.accountId, line.expectedId, bookingId)
  else return
  take(await source.value.statement(statementId.value))
})

const {show: discardOpen, requestDelete, confirm: confirmDiscard, failure: discardFailure} = useConfirmDelete<number>({
  onDelete: id => source.value.removeStatement(id),
  onSuccess: async () => { await router.push(source.value.accountHref(view.value?.statement.accountId ?? 0)) },
})

function setChoice(lineId: number, next: StatementChoice | undefined) {
  if (!next) return
  const updated = new Map(choices.value)
  updated.set(lineId, next)
  choices.value = updated
}
</script>

<template>
  <ViewContent :title="view?.statement.fileName || t('pages.finance-statement.title')" :subtitle="t('pages.finance-statement.subtitle')">
    <AsyncSection :loading="loading" :failure="failure">
      <div v-if="view" class="space-y-4">
        <Alert v-if="view.statement.knownLines > 0" variant="info" data-testid="finance-statement-known">
          {{ t('finance.statements.knownLines', {count: view.statement.knownLines}) }}
        </Alert>
        <Alert v-if="done" variant="success" data-testid="finance-statement-done">{{ t('finance.statements.done') }}</Alert>
        <StatementActions v-else :account-id="view.statement.accountId" :account-href="source.accountHref(view.statement.accountId)" :count="decisions.length" :running="running"
                          :discardable="!anyConfirmed" @confirm="confirm" @discard="requestDelete(view.statement.id)"/>
        <FailureAlert :failure="confirmFailure ?? undoFailure ?? discardFailure"/>
        <StatementLineCard v-for="line in view.lines" :key="line.line.id" :model-value="choices.get(line.line.id)" :view="line"
                           :categories="categories" :invoices="invoices" :dues="dues" :expected="expected" :funds="funds" :undoing="undoing" :undoes-expected="source.partner === null"
                           @update:model-value="next => setChoice(line.line.id, next)" @undo="undo"/>
      </div>
    </AsyncSection>
    <ConfirmDeleteModal v-model="discardOpen" :message="t('finance.statements.discardConfirm')" confirm-test-id="finance-statement-discard-confirm"
                        @confirm="confirmDiscard"/>
  </ViewContent>
</template>
